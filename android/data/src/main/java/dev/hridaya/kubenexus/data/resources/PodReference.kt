package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType
import dev.hridaya.kubenexus.domain.resources.WORKLOAD_TYPES
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** A Service or a workload that an object's spec names, and through which it leads to pods. */
internal data class PodReference(val type: ResourceType, val namespace: String, val name: String)

private val TYPES_BY_KIND = (WORKLOAD_TYPES + ResourceKinds.Services.type).associateBy { it.kind }

/** Fields that hold Services without having to say so: Ingress, Gateway API, Traefik, webhooks. */
private val SERVICE_FIELDS = setOf("service", "services", "backendRef", "backendRefs")

/**
 * Every reference in an object's spec, wherever it sits, so that a kind nobody has thought of yet
 * still leads to its pods. One without a namespace is in the object's own [namespace].
 */
internal fun podReferences(objectJson: String, namespace: String): List<PodReference> {
    val found = LinkedHashSet<PodReference>()
    fun visit(field: String, element: JsonElement) {
        when (element) {
            is JsonArray -> element.forEach { visit(field, it) }
            is JsonObject -> {
                referenceIn(field, element, namespace)?.let(found::add)
                element.forEach { (child, value) -> visit(child, value) }
            }

            is JsonPrimitive -> Unit
        }
    }
    K8sJson.parseToJsonElement(objectJson).jsonObject["spec"]?.let { visit("spec", it) }
    return found.toList()
}

private fun referenceIn(field: String, element: JsonObject, namespace: String): PodReference? {
    val name = element.text("name") ?: return null
    val kind = element.text("kind") ?: ResourceKinds.Services.type.kind.takeIf { field in SERVICE_FIELDS }
    val type = TYPES_BY_KIND[kind] ?: return null
    // Other groups have kinds of the same name, such as a Knative Service.
    val group = element.text("group") ?: element.text("apiVersion")?.substringBeforeLast('/', "")
    if (group != null && group != type.group) return null
    return PodReference(type, element.text("namespace") ?: namespace, name)
}

private fun JsonObject.text(field: String): String? =
    (this[field] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
