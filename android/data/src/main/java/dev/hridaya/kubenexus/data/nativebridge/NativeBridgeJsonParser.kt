package dev.hridaya.kubenexus.data.nativebridge

import dev.hridaya.kubenexus.domain.clusters.ClusterHealth
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray
import org.json.JSONObject

/**
 * Transforms raw JSON payloads from the native Go runtime into domain models.
 */
@Singleton
internal class NativeBridgeJsonParser @Inject constructor() {

    /**
     * Parses the discovery payload of `Client.listAPIResourcesJSON()`: an array
     * of `{groupVersion, resources:[...]}` listings, into [ApiResource]s sorted
     * by group (core first) then name, without the
     * verbless entries `kubectl api-resources` also hides.
     */
    fun parseApiResources(payload: String): List<ApiResource> {
        if (payload.isBlank()) return emptyList()
        return JSONArray(payload).objects().flatMap(::parseListing)
            .distinctBy { it.groupVersion to it.name }
            .filter { it.verbs.isNotEmpty() }
            .sortedWith(compareBy({ it.group }, { it.name }, { it.groupVersion }))
    }

    private fun parseListing(listing: JSONObject): List<ApiResource> {
        val groupVersion = listing.optString("groupVersion", "")
        return listing.optJSONArray("resources")?.objects().orEmpty().map { resource ->
            ApiResource(
                name = resource.optString("name", ""),
                singularName = resource.optString("singularName", ""),
                isNamespaced = resource.optBoolean("namespaced", true),
                kind = resource.optString("kind", ""),
                group = groupVersion.substringBefore('/', missingDelimiterValue = ""),
                version = groupVersion.substringAfter('/'),
                groupVersion = groupVersion,
                verbs = resource.optJSONArray("verbs")?.toStringList().orEmpty(),
                shortNames = resource.optJSONArray("shortNames")?.toStringList().orEmpty(),
                categories = resource.optJSONArray("categories")?.toStringList().orEmpty(),
            )
        }
    }

    /**
     * Parses the `definitions` map out of an OpenAPI document. The document is
     * multi-megabyte, so a caller parses it once for all its lookups.
     */
    fun parseDefinitions(schemaJson: String): JSONObject? {
        if (schemaJson.isBlank()) return null
        return JSONObject(schemaJson).optJSONObject("definitions")
    }

    /**
     * Returns null when the schema has no definition matching the resource or
     * kind, so callers can decide whether a fallback is worth persisting.
     */
    fun findDefinition(
        definitions: JSONObject,
        resourceOrKind: String,
        groupVersion: String,
        nowMillis: Long,
    ): ResourceExplain? {
        val (definition, gvk) = definitionsByGvk(definitions).firstOrNull { (_, gvk) ->
            val kind = gvk.optString("kind")
            val version = gvk.optString("version")
            val isKindMatch = kind.equals(resourceOrKind, ignoreCase = true) ||
                "${kind}s".equals(resourceOrKind, ignoreCase = true)
            val isVersionMatch = groupVersion.isBlank() ||
                version.equals(groupVersion, ignoreCase = true) ||
                "${gvk.optString("group")}/$version".equals(groupVersion, ignoreCase = true)
            isKindMatch && isVersionMatch
        } ?: return null
        return buildExplainFromDefinition(definition, gvk, nowMillis)
    }

    /**
     * Exact GVK lookup — the kubectl approach. Discovery maps a resource name,
     * singular name or kind to group+version+kind; this finds the schema
     * definition carrying that GVK. Handles irregular plurals ("policies" ->
     * Policy) and every custom resource installed on the cluster.
     */
    fun findDefinitionByGvk(
        definitions: JSONObject,
        group: String,
        version: String,
        kind: String,
        nowMillis: Long,
    ): ResourceExplain? {
        val (definition, gvk) = definitionByGvk(definitions, group, version, kind) ?: return null
        return buildExplainFromDefinition(definition, gvk, nowMillis)
    }

    /**
     * The whole tree of fields of one kind, or null when the schema does not define it.
     *
     * shortcut: the tree keeps all of [definitions] in memory for as long as it is used; copy
     * out only the definitions the kind reaches if editing runs short of memory on large clusters.
     */
    fun findSchema(
        definitions: JSONObject,
        group: String,
        version: String,
        kind: String,
    ): SchemaNode? = definitionByGvk(definitions, group, version, kind)
        ?.let { (definition, _) -> schemaNode(definition, definitions) }

    private fun schemaNode(property: JSONObject, definitions: JSONObject): SchemaNode {
        val target = property.optString("\$ref").takeIf { it.isNotEmpty() }
            ?.let { definitions.optJSONObject(it.removePrefix("#/definitions/")) ?: JSONObject() }
            ?: property
        val properties = target.optJSONObject("properties")
        val type = when {
            target.optString("format") == "int-or-string" ||
                target.optBoolean("x-kubernetes-int-or-string") -> SchemaType.INTEGER_OR_TEXT

            properties != null -> SchemaType.OBJECT
            else -> SCHEMA_TYPES[target.optString("type")] ?: SchemaType.ANY
        }
        return SchemaNode(
            type = type,
            description = property.optString("description")
                .ifEmpty { target.optString("description") },
            choices = target.optJSONArray("enum")?.toStringList().orEmpty()
                .takeIf { type == SchemaType.TEXT }.orEmpty(),
            required = target.optJSONArray("required")?.toStringList().orEmpty().toSet(),
            fields = {
                properties?.sortedKeys().orEmpty().mapNotNull { name ->
                    properties?.optJSONObject(name)?.let { name to schemaNode(it, definitions) }
                }.toMap()
            },
            items = {
                (target.optJSONObject("items") ?: target.optJSONObject("additionalProperties"))
                    ?.let { schemaNode(it, definitions) }
            },
        )
    }

    /** The definition of a kind, with the entry of its GVK list that matched. */
    private fun definitionByGvk(
        definitions: JSONObject,
        group: String,
        version: String,
        kind: String,
    ): Pair<JSONObject, JSONObject>? {
        if (kind.isBlank()) return null
        return definitionsByGvk(definitions).firstOrNull { (_, gvk) ->
            gvk.optString("kind").equals(kind, ignoreCase = true) &&
                gvk.optString("group").equals(group, ignoreCase = true) &&
                gvk.optString("version").equals(version, ignoreCase = true)
        }
    }

    /** Every definition with each entry of its GVK list, sorted so that lookups always match the same one. */
    private fun definitionsByGvk(definitions: JSONObject): Sequence<Pair<JSONObject, JSONObject>> =
        definitions.sortedKeys().asSequence()
            .mapNotNull(definitions::optJSONObject)
            .flatMap { definition ->
                definition.optJSONArray("x-kubernetes-group-version-kind")?.objects().orEmpty()
                    .map { gvk -> definition to gvk }
            }

    private fun buildExplainFromDefinition(
        definition: JSONObject,
        gvk: JSONObject,
        nowMillis: Long,
    ): ResourceExplain {
        val group = gvk.optString("group")
        val version = gvk.optString("version")
        val required = mutableSetOf<String>()
        definition.optJSONArray("required")?.let { arr ->
            for (r in 0 until arr.length()) required.add(arr.getString(r))
        }

        val fields = ArrayList<ResourceField>()
        val props = definition.optJSONObject("properties")
        for (name in props?.sortedKeys().orEmpty()) {
            val prop = props!!.getJSONObject(name)
            var type = prop.optString("type", "object").ifBlank { "object" }
            if (!prop.isNull("\$ref") && prop.optString("\$ref").isNotEmpty()) {
                type = prop.optString("\$ref").substringAfterLast('.')
            }
            prop.optString("format", "").takeIf { it.isNotEmpty() }?.let { type += " ($it)" }
            fields.add(
                ResourceField(
                    name = name,
                    type = type,
                    description = prop.optString("description", ""),
                    isRequired = name in required,
                ),
            )
        }

        return ResourceExplain(
            kind = gvk.optString("kind"),
            group = group,
            version = version,
            groupVersion = if (group.isEmpty()) version else "$group/$version",
            description = definition.optString("description", ""),
            fields = fields,
            lastUpdated = nowMillis,
        )
    }

    /**
     * Parses the JSON payload of `Client.checkHealthJSON()` into [ClusterHealth].
     */
    fun parseClusterHealth(clusterHealth: String): ClusterHealth {
        if (clusterHealth.isBlank()) return ClusterHealth()
        val healthObject = JSONObject(clusterHealth)
        return ClusterHealth(
            isLive = healthObject.optBoolean("livez", false),
            isReady = healthObject.optBoolean("readyz", false),
            isHealthy = healthObject.optBoolean("healthz", false),
            serverVersion = healthObject.optString("serverVersion", ""),
            statusMessage = healthObject.optString("statusMessage", ""),
        )
    }

    private fun JSONObject.sortedKeys(): List<String> {
        val names = ArrayList<String>()
        val iter = keys()
        while (iter.hasNext()) names.add(iter.next())
        return names.sorted()
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length(), ::getJSONObject)

    private fun JSONArray.toStringList(): List<String> {
        val stringList = ArrayList<String>(length())
        for (index in 0 until length()) {
            stringList.add(getString(index))
        }
        return stringList
    }

    private companion object {
        val SCHEMA_TYPES = mapOf(
            "string" to SchemaType.TEXT,
            "integer" to SchemaType.INTEGER,
            "number" to SchemaType.NUMBER,
            "boolean" to SchemaType.BOOLEAN,
            "object" to SchemaType.OBJECT,
            "array" to SchemaType.LIST,
        )
    }
}
