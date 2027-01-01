package dev.hridaya.kubenexus.data.resources

import dev.hridaya.kubenexus.data.source.remote.dto.EventDto
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import dev.hridaya.kubenexus.domain.resources.ResourceKind
import kotlin.reflect.KClass
import kotlin.reflect.cast

/**
 * Gives a [codec] found by its resource type the types [kind] declares. Each decoded value is
 * checked, so a codec registered for the wrong kind fails here rather than on a screen.
 */
internal class TypedCodec<Summary : KubeObjectSummary, Details : Any>(
    override val kind: ResourceKind<Summary, Details>,
    private val codec: ResourceCodec<*, *>,
) : ResourceCodec<Summary, Details> {

    override val showsEvents: Boolean get() = codec.showsEvents

    override fun decodeSummaries(listJson: String): List<Summary> =
        codec.decodeSummaries(listJson).map { kind.summaryClass.cast(it) }

    override fun decodeList(listJson: String): LiveList<Summary> =
        codec.decodeList(listJson).typed(kind.summaryClass)

    override fun decodeObject(objectJson: String): LiveObject<Summary> =
        codec.decodeObject(objectJson).typed(kind.summaryClass)

    override fun toDetails(objectJson: String, events: List<EventDto>?): Details =
        kind.detailsClass.cast(codec.toDetails(objectJson, events))
}

internal fun <S : KubeObjectSummary> LiveList<*>.typed(summaryClass: KClass<S>): LiveList<S> =
    LiveList(resourceVersion, objects.map { it.typed(summaryClass) })

private fun <S : KubeObjectSummary> LiveObject<*>.typed(summaryClass: KClass<S>): LiveObject<S> =
    LiveObject(namespace, name, resourceVersion, summaryClass.cast(summary))
