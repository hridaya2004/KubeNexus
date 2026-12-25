package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.domain.resources.ResourceKinds
import dev.hridaya.kubenexus.domain.resources.ResourceType

/** Stands for the object's name, wherever a starter repeats it. */
private const val NAME = "\$name"

/** A blank to fill in with text. */
private const val TEXT = ""

/** A blank to fill in with a number. */
private val NUMBER: Any? = null

/**
 * What a new object of each kind opens with, besides its metadata. Every [TEXT] and [NUMBER]
 * becomes a question of the create form, so a kind needs nothing more than an entry here.
 */
private val STARTERS: Map<ResourceType, Map<String, Any?>> = mapOf(
    ResourceKinds.ReplicaSets.type to spec(
        "replicas" to 1,
        "selector" to SELECTOR,
        "template" to podTemplate(),
    ),
    ResourceKinds.StatefulSets.type to spec(
        "replicas" to 1,
        "serviceName" to NAME,
        "selector" to SELECTOR,
        "template" to podTemplate(),
    ),
    ResourceKinds.DaemonSets.type to spec("selector" to SELECTOR, "template" to podTemplate()),
    ResourceKinds.Jobs.type to spec("template" to podTemplate("restartPolicy" to "Never")),
    ResourceKinds.CronJobs.type to spec(
        "schedule" to TEXT,
        "jobTemplate" to spec("template" to podTemplate("restartPolicy" to "Never")),
    ),
    ResourceKinds.Ingresses.type to spec(
        "rules" to listOf(
            mapOf(
                "host" to TEXT,
                "http" to mapOf(
                    "paths" to listOf(
                        mapOf(
                            "path" to "/",
                            "pathType" to "Prefix",
                            "backend" to mapOf(
                                "service" to mapOf(
                                    "name" to TEXT,
                                    "port" to mapOf("number" to NUMBER),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        ),
    ),
    ResourceKinds.PersistentVolumeClaims.type to spec(
        "accessModes" to listOf("ReadWriteOnce"),
        "resources" to mapOf("requests" to mapOf("storage" to TEXT)),
    ),
)

private val SELECTOR get() = mapOf("matchLabels" to mapOf("app" to NAME))

private fun spec(vararg fields: Pair<String, Any?>): Map<String, Any?> =
    mapOf("spec" to mapOf(*fields))

private fun podTemplate(vararg fields: Pair<String, Any?>): Map<String, Any?> = mapOf(
    "metadata" to mapOf("labels" to mapOf("app" to NAME)),
    "spec" to podSpec(name = NAME, image = TEXT, port = "") + fields,
)

/** A new object of [type]. A kind without a starter opens with its metadata alone. */
fun startDraft(type: ResourceType): ManifestDraft {
    val metadata = buildMap {
        put("name", NAME)
        if (type.namespaced) put("namespace", K8sNames.DEFAULT_NAMESPACE)
        put("labels", mapOf("app" to NAME))
    }
    val starter = mapOf("apiVersion" to type.apiVersion, "kind" to type.kind, "metadata" to metadata) +
            STARTERS[type].orEmpty()
    val leaves = starter.leaves()
    val namePaths = leaves.filter { it.second == NAME }.map { it.first }
    return ManifestDraft(
        type = type,
        root = namePaths.fold(starter) { tree, path -> tree.with(path, "") },
        questions = leaves.filter { it.second == TEXT || it.second == NUMBER }
            .map { (path, blank) -> Question(path, isNumber = blank == NUMBER) },
        namePaths = namePaths,
    )
}
