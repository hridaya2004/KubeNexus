package dev.hridaya.kubenexus.domain.logcat

import dev.hridaya.kubenexus.core.common.result.Result

class DumpLogcatUseCase(private val repository: LogcatRepository) {
    suspend operator fun invoke(maxLines: Int): Result<List<LogcatEntry>> =
        repository.dumpLogs(maxLines)
}
