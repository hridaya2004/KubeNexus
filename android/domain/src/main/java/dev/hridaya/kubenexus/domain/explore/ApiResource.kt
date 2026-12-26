package dev.hridaya.kubenexus.domain.explore

data class ApiResource(
    val name: String,
    val singularName: String = "",
    val isNamespaced: Boolean = true,
    val kind: String,
    val group: String = "",
    val version: String = "",
    val groupVersion: String = "",
    val verbs: List<String> = emptyList(),
    val shortNames: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
)

data class ResourceField(
    val name: String,
    val type: String,
    val description: String,
    val isRequired: Boolean = false,
)

data class ResourceExplain(
    val kind: String,
    val group: String = "",
    val version: String = "",
    val groupVersion: String = "",
    val description: String,
    val fields: List<ResourceField> = emptyList(),
    val lastUpdated: Long,
)
