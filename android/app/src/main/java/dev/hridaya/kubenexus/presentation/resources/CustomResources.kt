package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.domain.clusters.ActiveCluster
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.explore.GetApiResourcesUseCase
import dev.hridaya.kubenexus.domain.explore.RefreshStaleApiResourcesUseCase
import dev.hridaya.kubenexus.domain.resources.BUILT_IN_API_GROUPS
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The custom resources among [apiResources], shown through the generic list and detail screens.
 *
 * shortcut: custom resources are told apart by their API group, not by listing the cluster's
 * CustomResourceDefinitions, so a CRD in a `*.k8s.io` group that is not named above shows too;
 * upgrade if that matters.
 */
fun customResourcePresentations(apiResources: List<ApiResource>): List<GenericPresentation> =
    genericPresentations(apiResources).filter { it.kind.type.group !in BUILT_IN_API_GROUPS }

/**
 * Every kind among [apiResources] that can be read, built-in ones included. Look a kind up in
 * [ResourceCatalog] first: only that knows, for one, that a Secret's values are to be hidden.
 */
fun genericPresentations(apiResources: List<ApiResource>): List<GenericPresentation> =
    apiResources
        .asSequence()
        .map { it.copy(group = it.group.ifBlank { it.groupVersion.substringBefore('/', "") }) }
        .filter { '/' !in it.name }
        .filter { "list" in it.verbs && "get" in it.verbs }
        .map { it.copy(version = it.version.ifBlank { it.groupVersion.substringAfter('/') }) }
        .distinctBy { "${it.group}/${it.name}" }
        .sortedBy { it.kind.lowercase() }
        .map { resource ->
            val gateway =
                GATEWAY_KINDS[resource.kind].takeIf { resource.group == GATEWAY_API_GROUP }
            GenericPresentation(
                kind = ResourceKinds.generic(
                    ResourceType(
                        group = resource.group,
                        version = resource.version,
                        plural = resource.name,
                        kind = resource.kind,
                        isNamespaced = resource.isNamespaced,
                    ),
                ),
                title = gateway?.title ?: resource.kind,
                description = gateway?.description ?: uiText(resource.name),
                icon = gateway?.icon ?: AppIcons.Outlined.Extension,
                isCreatable = "create" in resource.verbs,
                // Of the built-in kinds, only those in the catalog: a Node or a definition takes much with it.
                isDeletable = "delete" in resource.verbs && resource.group !in BUILT_IN_API_GROUPS,
            )
        }
        .toList()

/**
 * The custom resources of the active cluster. Unlike the kinds in [ResourceCatalog] they are only
 * known once the cluster has been asked: the cached API resources show at once, and asking again,
 * whenever the cluster changes, brings in ones installed since. A failed refresh keeps the cache.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class CustomResourceCatalog @Inject constructor(
    activeCluster: ActiveCluster,
    getApiResources: GetApiResourcesUseCase,
    private val refreshStale: RefreshStaleApiResourcesUseCase,
    @ApplicationScope scope: CoroutineScope,
) {
    private val clusterId = activeCluster.state.map { it.cluster?.id }.distinctUntilChanged()

    private val apiResources = clusterId.flatMapLatest { getApiResources.getStream(it) }

    val presentations: StateFlow<List<GenericPresentation>> = apiResources
        .map(::customResourcePresentations)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** Every kind of the cluster, see [genericPresentations]. For opening one object, not for lists. */
    val allKinds: StateFlow<List<GenericPresentation>> = apiResources
        .map(::genericPresentations)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        scope.launch {
            clusterId.filterNotNull().collectLatest { refreshStale(it, System.currentTimeMillis()) }
        }
    }
}
