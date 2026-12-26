package dev.hridaya.kubenexus.domain.logcat

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class GetLogcatStreamUseCase @Inject constructor(private val repository: LogcatRepository) {
    operator fun invoke(maxBufferSize: Int): Flow<List<LogcatEntry>> =
        repository.streamLogs(maxBufferSize)
}
