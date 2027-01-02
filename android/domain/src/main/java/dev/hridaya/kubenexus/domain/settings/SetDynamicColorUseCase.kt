package dev.hridaya.kubenexus.domain.settings

class SetDynamicColorUseCase(
    private val repository: ThemePreferencesRepository,
) {
    suspend operator fun invoke(enabled: Boolean) = repository.setDynamicColor(enabled)
}
