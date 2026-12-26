package dev.hridaya.kubenexus.presentation.resources

import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.ui.icons.AppIcons

internal const val GATEWAY_API_GROUP = "gateway.networking.k8s.io"

internal data class GatewayKind(val title: String, val description: UiText, val icon: ImageVector)

/** The Gateway API kinds the app knows, in the order they are listed. */
internal val GATEWAY_KINDS = linkedMapOf(
    "GatewayClass" to GatewayKind(
        "GatewayClasses",
        uiText(R.string.resources_kinds_of_gateway_the_cluster),
        AppIcons.Outlined.Schema,
    ),
    "Gateway" to GatewayKind(
        "Gateways",
        uiText(R.string.resources_entry_points_for_traffic_into),
        AppIcons.Outlined.Router,
    ),
    "ListenerSet" to GatewayKind(
        "ListenerSets",
        uiText(R.string.resources_extra_listeners_for_a_gateway),
        AppIcons.Outlined.Hearing,
    ),
    "HTTPRoute" to GatewayKind(
        "HTTPRoutes",
        uiText(R.string.resources_http_and_https_routing_into),
        AppIcons.Outlined.AltRoute,
    ),
    "GRPCRoute" to GatewayKind(
        "GRPCRoutes",
        uiText(R.string.resources_grpc_routing_into_services),
        AppIcons.Outlined.SwapHoriz,
    ),
    "TLSRoute" to GatewayKind(
        "TLSRoutes",
        uiText(R.string.resources_tls_routing_by_server_name),
        AppIcons.Outlined.EnhancedEncryption,
    ),
    "TCPRoute" to GatewayKind(
        "TCPRoutes",
        uiText(R.string.resources_tcp_routing_into_services),
        AppIcons.Outlined.Cable,
    ),
    "UDPRoute" to GatewayKind(
        "UDPRoutes",
        uiText(R.string.resources_udp_routing_into_services),
        AppIcons.Outlined.Send,
    ),
    "ReferenceGrant" to GatewayKind(
        "ReferenceGrants",
        uiText(R.string.resources_allow_references_across_namespaces),
        AppIcons.Outlined.Handshake,
    ),
    "BackendTLSPolicy" to GatewayKind(
        "BackendTLSPolicies",
        uiText(R.string.resources_tls_from_a_gateway_to),
        AppIcons.Outlined.Policy,
    ),
)

val ResourcePresentation<*>.isGatewayApi: Boolean
    get() = kind.type.group == GATEWAY_API_GROUP

/**
 * The built-in groups, with the Gateway API kinds among [discovered] under Networking: the
 * project is Kubernetes' own, but a cluster only serves it once its CRDs are installed.
 */
fun ResourceCatalog.groupsWith(discovered: List<ResourcePresentation<*>>): List<ResourceGroup> {
    val order = GATEWAY_KINDS.keys.toList()
    val gateway = discovered
        .filter { it.isGatewayApi }
        .sortedBy { order.indexOf(it.kind.type.kind).takeIf { index -> index >= 0 } ?: order.size }
    return groups.map { group ->
        if (group.title == NETWORKING) group.copy(resources = group.resources + gateway) else group
    }
}

fun ResourceCatalog.allWith(discovered: List<ResourcePresentation<*>>): List<ResourcePresentation<*>> =
    groupsWith(discovered).flatMap { it.resources }
