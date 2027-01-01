package dev.hridaya.kubenexus.presentation.logs

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.produce
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Groups items that arrive within [windowMs] of the first one in a group into a single list.
 *
 * Nothing is dropped, and when the upstream ends or fails, the group gathered so far is
 * emitted before the completion or failure is passed on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun <T> Flow<T>.batched(windowMs: Long): Flow<List<T>> = flow {
    coroutineScope {
        // Closed with the failure rather than failing, which would cancel the gathered group.
        val upstream = produce<T>(capacity = Channel.UNLIMITED) {
            runCatching { this@batched.collect { send(it) } }.onFailure { failure ->
                if (failure is CancellationException) throw failure
                close(failure)
            }
        }
        for (first in upstream) {
            val group = mutableListOf(first)
            delay(windowMs)
            var next = upstream.tryReceive()
            while (next.isSuccess) {
                group += next.getOrThrow()
                next = upstream.tryReceive()
            }
            emit(group)
        }
    }
}
