package dev.hridaya.kubenexus.domain.logs

import dev.hridaya.kubenexus.core.common.dispatcher.DispatcherProvider
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.core.security.LogSanitizer
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** Redacts credentials from logs and uploads them; call only once the user has agreed. */
class UploadLogsUseCase @Inject constructor(
    private val repository: LogPasteRepository,
    private val dispatcherProvider: DispatcherProvider,
) {
    suspend operator fun invoke(provider: LogPasteProvider, content: String): Result<String> {
        if (content.isBlank()) return Result.Error(AppError.Validation("Cannot export empty logs"))
        return withContext(dispatcherProvider.io) {
            repository.upload(
                provider,
                LogSanitizer.sanitize(content),
            )
        }
    }
}
