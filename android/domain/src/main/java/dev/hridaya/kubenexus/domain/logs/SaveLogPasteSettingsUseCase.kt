package dev.hridaya.kubenexus.domain.logs

class SaveLogPasteSettingsUseCase(private val repository: LogPasteRepository) {
    suspend operator fun invoke(settings: LogPasteSettings) = repository.save(settings)
}
