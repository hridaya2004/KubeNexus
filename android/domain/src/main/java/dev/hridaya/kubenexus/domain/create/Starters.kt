package dev.hridaya.kubenexus.domain.create

import dev.hridaya.kubenexus.core.common.util.K8sNames
import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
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
    ResourceKinds.Pods.type to mapOf("spec" to podSpec()),
    ResourceKinds.Deployments.type to spec(
        "replicas" to 1,
        "selector" to SELECTOR,
        "template" to podTemplate(),
    ),
    // Pods made in the app carry their owner's name as this label.
    ResourceKinds.Services.type to spec(
        "selector" to mapOf("app" to TEXT),
        "ports" to listOf(mapOf("port" to NUMBER, "targetPort" to NUMBER)),
        "type" to "ClusterIP",
    ),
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
    ResourceKinds.Namespaces.type to emptyMap(),
)

private val SELECTOR get() = mapOf("matchLabels" to mapOf("app" to NAME))

private fun spec(vararg fields: Pair<String, Any?>): Map<String, Any?> =
    mapOf("spec" to mapOf(*fields))

private fun podTemplate(vararg fields: Pair<String, Any?>): Map<String, Any?> = mapOf(
    "metadata" to mapOf("labels" to mapOf("app" to NAME)),
    "spec" to podSpec() + fields,
)

private fun podSpec(): Map<String, Any?> =
    mapOf("containers" to listOf(mapOf("name" to NAME, "image" to TEXT)))

/** Whether the kind has a starter of its own, rather than one made by [withRequired]. */
val ManifestDraft.hasStarter: Boolean get() = type in STARTERS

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
            .map { (path, blank) -> Question(path, if (blank == NUMBER) SchemaType.INTEGER else SchemaType.TEXT) },
        namePaths = namePaths,
    )
}

/**
 * This draft with every field that [schema] requires, each blank a question. It stands in for
 * the starter of a kind that has none, and leaves alone what is already there.
 */
fun ManifestDraft.withRequired(schema: SchemaNode): ManifestDraft {
    val questions = mutableListOf<Question>()
    // Many kinds do not mark their spec as required, though they are nothing without one.
    val names = schema.required + "spec" - root.keys - "status"
    val added = schema.blankFields(names, emptyList(), questions)
    return copy(root = root + added, questions = this.questions + questions)
}

private fun SchemaNode.blankFields(
    names: Set<String>,
    path: List<String>,
    questions: MutableList<Question>,
): Map<String, Any?> = names.sorted().mapNotNull { name ->
    val field = fields[name]?.takeIf { it.type != SchemaType.ANY } ?: return@mapNotNull null
    name to field.blank(path + name, questions)
}.toMap()

private fun SchemaNode.blank(path: List<String>, questions: MutableList<Question>): Any? =
    when (type) {
        SchemaType.OBJECT -> blankFields(required, path, questions)
        SchemaType.LIST -> listOfNotNull(
            // A list of itself would never end.
            items?.takeIf { it.type != SchemaType.ANY && path.size < MAX_DEPTH }
                ?.blank(path + "0", questions),
        )

        SchemaType.BOOLEAN -> false
        else -> choices.singleOrNull() ?: TEXT.also { questions += Question(path, type) }
    }

private const val MAX_DEPTH = 12
