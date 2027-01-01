package dev.hridaya.kubenexus.domain.resources

/**
 * The list row of any kind that has no summary fields of its own: what every
 * Kubernetes object carries, and its [status] where the kind has one. A new resource kind that needs nothing more gets
 * listed and described with these and no per-kind models.
 */
data class GenericObjectSummary(
    override val id: String,
    override val name: String,
    override val namespace: String,
    override val creationTimestampMillis: Long?,
    override val links: ObjectLinks = ObjectLinks(),
    /** Null for a kind that reports nothing about how it is doing, such as a ConfigMap. */
    val status: ObjectStatus? = null,
) : KubeObjectSummary

/** One key of an object's data, such as a ConfigMap or Secret entry. */
data class DataEntry(
    val key: String,
    /** Null when the value is not text, which is shown as a size instead. */
    val value: String?,
    val sizeBytes: Int,
    /** The value as the API stores it, base64 for a Secret; null for kinds that store text. */
    val encoded: String? = null,
)

/** The describe view of a [GenericObjectSummary] kind. */
data class GenericObjectDetails(
    val name: String,
    /** Empty for cluster-scoped objects. */
    val namespace: String,
    val creationTimestampMillis: Long?,
    val labels: Map<String, String>,
    val annotations: Map<String, String>,
    /** The object's own `type` field, e.g. a Secret's "Opaque"; null when it has none. */
    val type: String?,
    val entries: List<DataEntry>,
    /** Values are credentials and stay hidden until the user reveals them. */
    val isSensitive: Boolean,
    /** The object's fields beyond metadata and data, such as a custom resource's spec and status, as JSON. */
    val fields: String? = null,
    val status: ObjectStatus? = null,
)

/**
 * A kind shown through [GenericObjectSummary] and [GenericObjectDetails]. [isSensitive] is the
 * single place a kind declares that its values are credentials, which the data layer reads to
 * decode them, and the screens read to hide, mask and encode them.
 */
class GenericKind(
    type: ResourceType,
    val isSensitive: Boolean = false,
) : ResourceKind<GenericObjectSummary, GenericObjectDetails>(
    type,
    GenericObjectSummary::class,
    GenericObjectDetails::class,
)
