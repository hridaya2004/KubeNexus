package dev.hridaya.kubenexus.data.logcat

import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.domain.logcat.LogcatEntry
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Keeps the newest [MAX_BUFFER_SIZE] KubeNexus log lines for the whole life of the process.
 *
 * It is started once at launch, so the Logcat screen opens onto everything logged since the
 * app began and only observes [logs]; opening or closing the screen starts and stops nothing.
 */
@Singleton
internal class LogcatCollector @Inject constructor(
    private val localDataSource: LogcatLocalDataSource,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private val _logs = MutableStateFlow<List<LogcatEntry>>(emptyList())
    val logs: StateFlow<List<LogcatEntry>> = _logs.asStateFlow()

    private var job: Job? = null

    fun start() {
        synchronized(this) {
            if (job?.isActive == true) return
            job = scope.launch {
                localDataSource.streamLogs(MAX_BUFFER_SIZE).collect { _logs.value = it }
            }
        }
    }

    /** Clears the system log and the buffer, then collects afresh so old lines are not re-sent. */
    suspend fun clear() {
        val previous = synchronized(this) { job.also { job = null } }
        previous?.cancelAndJoin()
        try {
            localDataSource.clearLogs()
            _logs.value = emptyList()
        } finally {
            start()
        }
    }

    companion object {
        const val MAX_BUFFER_SIZE = 2000
    }
}
