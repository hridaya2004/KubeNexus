package dev.hridaya.kubenexus.domain.logs

import dev.hridaya.kubenexus.core.common.result.Result

/** Asks the server at a host which paste protocol it speaks. Nothing but the request is sent. */
class DetectLogPasteServerUseCase(private val repository: LogPasteRepository) {
    suspend operator fun invoke(host: String): Result<LogPasteProvider> = repository.detect(host)
}
