package dev.hridaya.kubenexus.domain.logcat

import dev.hridaya.kubenexus.core.common.result.Result

class ClearLogcatUseCase(private val repository: LogcatRepository) {
    suspend operator fun invoke(): Result<Unit> = repository.clearLogs()
}
