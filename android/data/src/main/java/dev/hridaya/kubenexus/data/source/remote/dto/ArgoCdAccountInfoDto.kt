package dev.hridaya.kubenexus.data.source.remote.dto

import dev.hridaya.kubenexus.domain.argocd.ArgoCdAccountInfo
import kotlinx.serialization.Serializable

/** Argo CD vouches for its local accounts itself. */
private const val LOCAL_ISSUER = "argocd"

/** What the native library's accountJSON gives. */
@Serializable
internal data class ArgoCdAccountInfoDto(
    val version: String = "",
    val issuer: String = "",
    val groups: List<String> = emptyList(),
) {
    fun toDomain() = ArgoCdAccountInfo(
        serverVersion = version,
        identityProvider = issuer.takeUnless { it.isEmpty() || it == LOCAL_ISSUER },
        groups = groups,
    )
}
