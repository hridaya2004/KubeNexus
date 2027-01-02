package dev.hridaya.kubenexus.domain.logcat

import kotlinx.coroutines.flow.Flow

class GetLogcatStreamUseCase(private val repository: LogcatRepository) {
    operator fun invoke(maxBufferSize: Int): Flow<List<LogcatEntry>> =
        repository.streamLogs(maxBufferSize)
}
