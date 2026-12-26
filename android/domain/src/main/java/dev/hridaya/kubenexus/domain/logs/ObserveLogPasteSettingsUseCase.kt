package dev.hridaya.kubenexus.domain.logs

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** The paste servers the user added and the one chosen for uploads. */
class ObserveLogPasteSettingsUseCase @Inject constructor(
    private val repository: LogPasteRepository,
) {
    operator fun invoke(): Flow<LogPasteSettings> = repository.settings
}
