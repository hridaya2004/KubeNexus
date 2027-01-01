package dev.hridaya.kubenexus.data.explore

import android.database.sqlite.SQLiteException
import android.util.Log
import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.common.result.catchingResult
import dev.hridaya.kubenexus.core.common.result.flatMap
import dev.hridaya.kubenexus.core.common.result.map
import dev.hridaya.kubenexus.core.common.result.onSuccess
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.clusters.ClusterCallRunner
import dev.hridaya.kubenexus.data.clusters.ResolvedCluster
import dev.hridaya.kubenexus.data.nativebridge.KubeNexusNativeBridge
import dev.hridaya.kubenexus.data.nativebridge.NativeBridgeJsonParser
import dev.hridaya.kubenexus.data.source.local.dao.ApiResourceDao
import dev.hridaya.kubenexus.data.source.local.dao.ExplainedResourceDao
import dev.hridaya.kubenexus.data.source.local.dao.OpenApiSchemaDao
import dev.hridaya.kubenexus.data.source.local.entity.OpenApiSchemaEntity
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.explore.ExploreRepository
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.resources.ResourceType
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal class ExploreRepositoryImpl @Inject constructor(
    private val clusterCalls: ClusterCallRunner,
    private val apiResourceDao: ApiResourceDao,
    private val explainedResourceDao: ExplainedResourceDao,
    private val openApiSchemaDao: OpenApiSchemaDao,
    private val nativeBridge: KubeNexusNativeBridge,
    private val jsonParser: NativeBridgeJsonParser,
    private val dispatcherProvider: DispatcherProvider,
) : ExploreRepository {

    /** Last schema download per cluster, so a CRD without a published definition does not refetch it. */
    private val schemaFetchedAt = ConcurrentHashMap<String, Long>()

    /** A schema too large to store, kept for the current session: (clusterId, json). */
    @Volatile
    private var oversizedSchema: Pair<String, String>? = null

    companion object {
        private const val SCHEMA_REFETCH_INTERVAL_MS = 10 * 60 * 1000L

        /** Leaves headroom under Android's 2 MB CursorWindow for the rest of the row. */
        private const val MAX_STORED_SCHEMA_BYTES = 1_800_000

        private const val TAG = "$APP_LOG_TAG_PREFIX/ExploreRepositoryImpl"
    }

    override fun getApiResourcesStream(clusterId: String?): Flow<List<ApiResource>> {
        if (clusterId == null) return flowOf(emptyList())
        return apiResourceDao.getApiResourcesStream(clusterId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getLastRefreshedStream(clusterId: String?): Flow<Long?> {
        if (clusterId == null) return flowOf(null)
        val key = "${clusterId}_api_resources"
        return apiResourceDao.getSyncMetadataStream(key)
    }

    override suspend fun fetchApiResources(clusterId: String?): Result<List<ApiResource>> =
        clusterCalls.run(clusterId, "Failed to discover API resources") { cluster ->
            nativeBridge.listApiResources(cluster.kubeconfig)
                .onSuccess { storeApiResources(cluster.id, it) }
        }

    /** Caches [resources] and drops the documentation of kinds the cluster no longer has. */
    private suspend fun storeApiResources(clusterId: String, resources: List<ApiResource>) {
        apiResourceDao.syncApiResources(
            clusterId = clusterId,
            resources = resources.map { it.toEntity(clusterId) },
            timestamp = System.currentTimeMillis(),
        )
        val activeIdentifiers = resources
            .flatMap { listOf(it.name, it.kind, it.singularName) }
            .filter { it.isNotBlank() }
            .map { it.lowercase() }
            .distinct()
        if (activeIdentifiers.isEmpty()) {
            explainedResourceDao.deleteExplainedResourcesForCluster(clusterId)
        } else {
            explainedResourceDao.deleteOrphanedExplainedResources(clusterId, activeIdentifiers)
        }
    }

    override suspend fun getCachedExplainedResource(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
    ): ResourceExplain? = withContext(dispatcherProvider.io) {
        if (clusterId == null) return@withContext null
        val normalizedResourceOrKind = resourceOrKind.trim().lowercase()
        explainedResourceDao.getExplainedResource(
            clusterId = clusterId,
            resourceOrKind = normalizedResourceOrKind,
            groupVersion = groupVersion,
        )?.toDomain()
    }

    override suspend fun explainResource(
        clusterId: String?,
        resourceOrKind: String,
        groupVersion: String,
        forceRefresh: Boolean,
    ): Result<ResourceExplain> =
        clusterCalls.run(clusterId, "Failed to fetch schema for $resourceOrKind") { cluster ->
            readingSchema(resourceOrKind) {
                explainResourceUnchecked(cluster, resourceOrKind, groupVersion, forceRefresh)
            }
        }

    override suspend fun resourceSchema(
        clusterId: String?,
        type: ResourceType,
    ): Result<SchemaNode> =
        clusterCalls.run(clusterId, "Failed to fetch schema for ${type.kind}") { cluster ->
            readingSchema(type.kind) {
                findInSchema(cluster, type.kind, forceRefresh = false) {
                    jsonParser.findSchema(it, type.group, type.version, type.kind)
                }
            }
        }

    /**
     * The schema is a multi-megabyte document from the cluster; a malformed one, or one too
     * large to parse on this device, must end in an error, not a crash.
     */
    private suspend fun <T> readingSchema(
        resourceOrKind: String,
        read: suspend () -> Result<T>,
    ): Result<T> =
        catchingResult(
            toError = { cause ->
                Log.w(TAG, LogSanitizer.withStackTrace("Explaining $resourceOrKind failed", cause))
                AppError.Unknown(
                    if (cause is OutOfMemoryError) {
                        "The cluster's API documentation is too large to load on this device."
                    } else {
                        "Couldn't read the API documentation for $resourceOrKind."
                    },
                    cause,
                )
            },
        ) { read() }

    private suspend fun explainResourceUnchecked(
        cluster: ResolvedCluster,
        resourceOrKind: String,
        groupVersion: String,
        forceRefresh: Boolean,
    ): Result<ResourceExplain> {
        val clusterId = cluster.id
        val now = System.currentTimeMillis()
        val normalizedResourceOrKind = resourceOrKind.trim().lowercase()

        // kubectl-style resolution: discovery maps the name, singular name or
        // kind to an exact GVK, which handles irregular plurals ("policies" ->
        // Policy) and every custom resource installed on this cluster.
        // The same name can exist in several groups ("events", "pods"), so the
        // requested groupVersion wins over list order.
        val matches = apiResourceDao.getApiResourcesList(clusterId)
            .filter {
                it.name.lowercase() == normalizedResourceOrKind ||
                    it.kind.lowercase() == normalizedResourceOrKind ||
                    it.singularName.lowercase() == normalizedResourceOrKind
            }
        val resolvedGvk = matches.firstOrNull { it.groupVersion == groupVersion }
            ?: matches.firstOrNull()

        return findInSchema(cluster, resourceOrKind, forceRefresh) { definitions ->
            resolvedGvk?.let {
                jsonParser.findDefinitionByGvk(definitions, it.group, it.version, it.kind, now)
            } ?: jsonParser.findDefinition(definitions, resourceOrKind, groupVersion, now)
        }.onSuccess {
            explainedResourceDao.insertExplainedResource(
                it.toEntity(clusterId, normalizedResourceOrKind),
            )
        }
    }

    /** What [find] makes of the stored schema, or of a fresh one when that lacks the resource. */
    private suspend fun <T : Any> findInSchema(
        cluster: ResolvedCluster,
        resourceOrKind: String,
        forceRefresh: Boolean,
        find: (JSONObject) -> T?,
    ): Result<T> {
        val now = System.currentTimeMillis()
        val stored = if (forceRefresh) null else storedSchema(cluster.id)
        val wasFetchedRecently = stored != null &&
            schemaFetchedAt[cluster.id]?.let { now - it < SCHEMA_REFETCH_INTERVAL_MS } == true
        val storedMatch = stored?.let(jsonParser::parseDefinitions)?.let(find)
        val match = when {
            storedMatch != null || wasFetchedRecently -> Result.Success(storedMatch)
            else -> fetchFreshSchema(cluster).map { jsonParser.parseDefinitions(it)?.let(find) }
        }
        return match.flatMap { found ->
            found?.let { Result.Success(it) } ?: Result.Error(
                AppError.NotFound("This cluster publishes no documentation for $resourceOrKind."),
            )
        }
    }

    private suspend fun fetchFreshSchema(cluster: ResolvedCluster): Result<String> =
        nativeBridge.openApiSchemaJson(cluster.kubeconfig).onSuccess { schemaJson ->
            schemaFetchedAt[cluster.id] = System.currentTimeMillis()
            val compressed = gzip(schemaJson)
            if (compressed.size <= MAX_STORED_SCHEMA_BYTES) {
                openApiSchemaDao.upsert(
                    OpenApiSchemaEntity(
                        clusterId = cluster.id,
                        schemaGzip = compressed,
                        fetchedAt = System.currentTimeMillis(),
                    ),
                )
            } else {
                // Too big for a CursorWindow even compressed (CRD-heavy clusters): a stored
                // row could be written but never read back. Keep it for this session only.
                openApiSchemaDao.deleteForCluster(cluster.id)
                oversizedSchema = cluster.id to schemaJson
            }
        }

    /**
     * The cached schema for [clusterId], or null. A row that cannot be read back (larger than
     * the 2 MB CursorWindow, or corrupt) is deleted, so the schema is fetched again instead of
     * failing on every explain.
     */
    private suspend fun storedSchema(clusterId: String): String? {
        oversizedSchema?.let { (id, json) -> if (id == clusterId) return json }
        return try {
            openApiSchemaDao.getForCluster(clusterId)?.let { gunzip(it.schemaGzip) }
        } catch (e: SQLiteException) {
            dropStoredSchema(clusterId, e)
        } catch (e: IOException) {
            dropStoredSchema(clusterId, e)
        }
    }

    private suspend fun dropStoredSchema(clusterId: String, cause: Exception): String? {
        Log.w(TAG, "Dropping an unreadable cached OpenAPI schema: ${LogSanitizer.sanitize(cause.message)}")
        openApiSchemaDao.deleteForCluster(clusterId)
        return null
    }

    private fun gzip(text: String): ByteArray = ByteArrayOutputStream().also { out ->
        GZIPOutputStream(out).use { it.write(text.toByteArray(Charsets.UTF_8)) }
    }.toByteArray()

    private fun gunzip(bytes: ByteArray): String =
        GZIPInputStream(bytes.inputStream()).use { it.readBytes().toString(Charsets.UTF_8) }
}
