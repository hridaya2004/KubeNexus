package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The manifest of a Job called [jobName] that runs [cronJobJson] now, the same one that
 * `kubectl create job --from=cronjob/…` makes. The CronJob owns it, so its Pods show there and it
 * goes when the CronJob does. Null when the CronJob cannot be read.
 */
internal fun jobOfCronJob(cronJobJson: String, jobName: String): String? {
    val cronJob = try {
        K8sJson.parseToJsonElement(cronJobJson) as? JsonObject
    } catch (_: SerializationException) {
        null
    }
    val metadata = cronJob?.child("metadata") ?: return null
    val template = cronJob.child("spec")?.child("jobTemplate") ?: return null
    val spec = template.child("spec") ?: return null
    val templateMetadata = template.child("metadata").orEmpty()
    val owner = JsonObject(
        mapOf(
            "apiVersion" to JsonPrimitive("batch/v1"),
            "kind" to JsonPrimitive("CronJob"),
        ) + metadata.filterKeys { it == "name" || it == "uid" },
    )
    val annotations = (templateMetadata["annotations"] as? JsonObject).orEmpty() +
        ("cronjob.kubernetes.io/instantiate" to JsonPrimitive("manual"))
    return JsonObject(
        mapOf(
            "apiVersion" to JsonPrimitive("batch/v1"),
            "kind" to JsonPrimitive("Job"),
            "metadata" to JsonObject(
                metadata.filterKeys { it == "namespace" } +
                    templateMetadata.filterKeys { it == "labels" } +
                    mapOf(
                        "name" to JsonPrimitive(jobName),
                        "annotations" to JsonObject(annotations),
                        "ownerReferences" to JsonArray(listOf(owner)),
                    ),
            ),
            "spec" to spec,
        ),
    ).toString()
}

private fun JsonObject.child(key: String): JsonObject? = this[key] as? JsonObject
