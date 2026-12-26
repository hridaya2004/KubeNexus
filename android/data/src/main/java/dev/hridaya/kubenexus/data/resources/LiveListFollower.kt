package dev.hridaya.kubenexus.data.resources

import android.util.Log
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.data.nativebridge.WatchHandle
import dev.hridaya.kubenexus.data.nativebridge.WatchListener
import dev.hridaya.kubenexus.data.source.remote.dto.K8sJson
import dev.hridaya.kubenexus.data.source.remote.dto.ObjectMetaDto
import dev.hridaya.kubenexus.domain.resources.KubeObjectSummary
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

/**
 * Keeps one list of objects current by listing it once and then following the API server's
 * watch from the version that list reports, instead of storing it anywhere.
 * See https://kubernetes.io/docs/reference/using-api/api-concepts/#efficient-detection-of-changes.
 *
 * Every failure ends in a fresh list, which is always correct: a watch that errors, an
 * expired resource version (410 Gone), or an event that cannot be decoded. Relisting backs
 * off exponentially while the cluster is unreachable. A watch the server merely closes
 * resumes from the last version seen, with no relist.
 */
internal class LiveListFollower<S : KubeObjectSummary>(
    private val codec: ResourceCodec<S, *>,
    private val list: suspend () -> Result<LiveList<S>>,
    private val startWatch: suspend (resourceVersion: String, listener: WatchListener) -> Result<WatchHandle>,
    /** Lists obtained elsewhere, such as by a manual refresh; adopted as if listed here. */
    private val adopted: Flow<LiveList<S>>,
    private val onListed: () -> Unit,
    /** Why live updates are interrupted, or null once they are flowing again. */
    private val onIssue: (String?) -> Unit = {},
) {

    private val objects = HashMap<String, LiveObject<S>>()

    /** The version to watch from; null means the list must be fetched first. */
    private var version: String? = null
    private var generation = 0

    /**
     * Emits the current objects, ordered by namespace then name, after the first list and after
     * every change. When the first list fails, emits an empty list once so a screen can render
     * its empty state, then keeps retrying. Runs until cancelled.
     */
    suspend fun run(emit: suspend (List<S>) -> Unit) = coroutineScope {
        val signals = Channel<Signal<S>>(Channel.UNLIMITED)
        launch { adopted.collect { signals.send(Signal.Listed(it)) } }

        var hasEmitted = false
        var backoffMillis = MIN_BACKOFF_MILLIS
        suspend fun publish() {
            emit(objects.values.sortedWith(ORDER).map { it.summary })
            hasEmitted = true
        }

        /** Waits, but takes a list handed in meanwhile instead of sitting on it; true if one arrived. */
        suspend fun wait(millis: Long): Boolean {
            val handedIn = withTimeoutOrNull(millis) {
                var listed: LiveList<S>? = null
                // Anything else is a leftover of a watch that has already ended.
                while (listed == null) listed = (signals.receive() as? Signal.Listed)?.list
                listed
            } ?: return false
            adopt(handedIn)
            publish()
            backoffMillis = MIN_BACKOFF_MILLIS
            return true
        }

        suspend fun backOff() {
            if (!wait(backoffMillis)) {
                backoffMillis =
                    (backoffMillis * 2).coerceAtMost(MAX_BACKOFF_MILLIS)
            }
        }

        while (true) {
            if (version == null) {
                when (val listed = list()) {
                    is Result.Success -> {
                        adopt(listed.data)
                        publish()
                        backoffMillis = MIN_BACKOFF_MILLIS
                    }

                    is Result.Error -> {
                        onIssue(listed.error.message)
                        if (!hasEmitted) publish()
                        backOff()
                        continue
                    }
                }
            }

            val watchGeneration = ++generation
            val listener = object : WatchListener {
                override fun onEvent(type: String, objectJson: String) {
                    signals.trySend(Signal.Event(watchGeneration, type, objectJson))
                }

                override fun onError(message: String) {
                    signals.trySend(Signal.Failed(watchGeneration, message))
                }

                override fun onDone() {
                    signals.trySend(Signal.Ended(watchGeneration))
                }
            }
            val handle = when (val started = startWatch(version.orEmpty(), listener)) {
                is Result.Success -> started.data.also { onIssue(null) }
                is Result.Error -> {
                    onIssue(started.error.message)
                    version = null
                    backOff()
                    continue
                }
            }

            val outcome = try {
                consume(signals, watchGeneration, ::publish)
            } finally {
                handle.cancel()
            }
            when (outcome) {
                Outcome.Ended -> wait(REWATCH_DELAY_MILLIS)
                Outcome.Failed -> backOff()
                Outcome.Adopted -> Unit
            }
        }
    }

    /** Applies signals until the watch ends, fails, or a list is adopted; publishes after each batch. */
    private suspend fun consume(
        signals: Channel<Signal<S>>,
        watchGeneration: Int,
        publish: suspend () -> Unit,
    ): Outcome {
        while (true) {
            var signal: Signal<S>? = signals.receive()
            var hasChanged = false
            var outcome: Outcome? = null
            while (signal != null && outcome == null) {
                when (signal) {
                    is Signal.Listed -> {
                        adopt(signal.list)
                        hasChanged = true
                        outcome = Outcome.Adopted
                    }

                    is Signal.Event -> if (signal.generation == watchGeneration) {
                        if (apply(signal)) {
                            hasChanged = true
                        } else {
                            onIssue("Received an update it could not read")
                            version = null
                            outcome = Outcome.Failed
                        }
                    }

                    is Signal.Failed -> if (signal.generation == watchGeneration) {
                        Log.w(
                            TAG,
                            "Watch failed, relisting: ${LogSanitizer.sanitize(signal.message)}",
                        )
                        onIssue(LogSanitizer.sanitize(signal.message).ifBlank { "The watch failed" })
                        version = null
                        outcome = Outcome.Failed
                    }

                    is Signal.Ended -> if (signal.generation == watchGeneration) {
                        outcome = Outcome.Ended
                    }
                }
                if (outcome == null) signal = signals.tryReceive().getOrNull()
            }
            if (hasChanged) publish()
            if (outcome != null) return outcome
        }
    }

    private fun adopt(listed: LiveList<S>) {
        objects.clear()
        listed.objects.associateByTo(objects) { it.key }
        version = listed.resourceVersion
        onListed()
    }

    /** Returns false when the event could not be decoded, which means the list can no longer be trusted. */
    private fun apply(event: Signal.Event): Boolean =
        try {
            when (event.type) {
                BOOKMARK -> advance(
                    K8sJson.decodeFromString(
                        Versioned.serializer(),
                        event.json,
                    ).metadata.resourceVersion,
                )

                DELETED -> codec.decodeObject(event.json).also { objects.remove(it.key) }
                    .let { advance(it.resourceVersion) }

                else -> codec.decodeObject(event.json).also { objects[it.key] = it }
                    .let { advance(it.resourceVersion) }
            }
            true
        } catch (e: SerializationException) {
            Log.w(TAG, "Unreadable ${event.type} event: ${LogSanitizer.sanitize(e.message)}")
            false
        }

    private fun advance(resourceVersion: String?) {
        if (!resourceVersion.isNullOrBlank()) version = resourceVersion
    }

    private enum class Outcome { Ended, Failed, Adopted }

    private sealed interface Signal<out S> {
        class Event(val generation: Int, val type: String, val json: String) : Signal<Nothing>
        class Failed(val generation: Int, val message: String) : Signal<Nothing>
        class Ended(val generation: Int) : Signal<Nothing>
        class Listed<S>(val list: LiveList<S>) : Signal<S>
    }

    @Serializable
    private class Versioned(val metadata: ObjectMetaDto = ObjectMetaDto())

    private companion object {
        const val TAG = "$APP_LOG_TAG_PREFIX/LiveListFollower"
        const val BOOKMARK = "BOOKMARK"
        const val DELETED = "DELETED"
        const val MIN_BACKOFF_MILLIS = 1_000L
        const val MAX_BACKOFF_MILLIS = 60_000L

        /** Keeps a server that closes every watch at once from being re-watched in a tight loop. */
        const val REWATCH_DELAY_MILLIS = 1_000L
        val ORDER = compareBy<LiveObject<*>>({ it.namespace }, { it.name })
    }
}
