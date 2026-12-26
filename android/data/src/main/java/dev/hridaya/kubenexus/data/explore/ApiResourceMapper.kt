package dev.hridaya.kubenexus.data.explore

import dev.hridaya.kubenexus.data.source.local.entity.ApiResourceEntity
import dev.hridaya.kubenexus.data.source.local.entity.ExplainedResourceEntity
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.domain.explore.ResourceExplain
import dev.hridaya.kubenexus.domain.explore.ResourceField
import org.json.JSONArray
import org.json.JSONObject

internal fun ApiResourceEntity.toDomain(): ApiResource = ApiResource(
    name = name,
    singularName = singularName,
    isNamespaced = namespaced,
    kind = kind,
    group = group,
    version = version,
    groupVersion = groupVersion,
    verbs = if (verbs.isBlank()) {
        emptyList()
    } else {
        verbs.split(",").map { it.trim() }
            .filter { it.isNotEmpty() }
    },
    shortNames = if (shortNames.isBlank()) {
        emptyList()
    } else {
        shortNames.split(",")
            .map { it.trim() }.filter { it.isNotEmpty() }
    },
    categories = if (categories.isBlank()) {
        emptyList()
    } else {
        categories.split(",")
            .map { it.trim() }.filter { it.isNotEmpty() }
    },
)

internal fun ApiResource.toEntity(clusterId: String): ApiResourceEntity = ApiResourceEntity(
    id = "${clusterId}_${groupVersion}_$name",
    clusterId = clusterId,
    name = name,
    singularName = singularName,
    namespaced = isNamespaced,
    kind = kind,
    group = group,
    version = version,
    groupVersion = groupVersion,
    verbs = verbs.joinToString(","),
    shortNames = shortNames.joinToString(","),
    categories = categories.joinToString(","),
)

internal fun ExplainedResourceEntity.toDomain(): ResourceExplain = ResourceExplain(
    kind = kind,
    group = group,
    version = version,
    groupVersion = groupVersion,
    description = description,
    fields = deserializeFields(fieldsJson),
    lastUpdated = lastUpdated,
)

internal fun ResourceExplain.toEntity(clusterId: String, resourceOrKind: String): ExplainedResourceEntity {
    val normalizedResource = resourceOrKind.trim().lowercase()
    return ExplainedResourceEntity(
        id = "${clusterId}_${normalizedResource}_$groupVersion",
        clusterId = clusterId,
        resourceOrKind = normalizedResource,
        kind = kind,
        group = group,
        version = version,
        groupVersion = groupVersion,
        description = description,
        fieldsJson = serializeFields(fields),
        lastUpdated = lastUpdated,
    )
}

private fun serializeFields(fields: List<ResourceField>): String {
    val fieldsJsonArray = JSONArray()
    for (field in fields) {
        val fieldJsonObject = JSONObject()
        fieldJsonObject.put("name", field.name)
        fieldJsonObject.put("type", field.type)
        fieldJsonObject.put("description", field.description)
        fieldJsonObject.put("required", field.isRequired)
        fieldsJsonArray.put(fieldJsonObject)
    }
    return fieldsJsonArray.toString()
}

private fun deserializeFields(json: String): List<ResourceField> {
    if (json.isBlank()) return emptyList()
    return try {
        val fieldsJsonArray = JSONArray(json)
        val fieldList = ArrayList<ResourceField>(fieldsJsonArray.length())
        for (index in 0 until fieldsJsonArray.length()) {
            val fieldJsonObject = fieldsJsonArray.getJSONObject(index)
            fieldList.add(
                ResourceField(
                    name = fieldJsonObject.optString("name", ""),
                    type = fieldJsonObject.optString("type", ""),
                    description = fieldJsonObject.optString("description", ""),
                    isRequired = fieldJsonObject.optBoolean("required", false),
                ),
            )
        }
        fieldList
    } catch (_: Exception) {
        emptyList()
    }
}
