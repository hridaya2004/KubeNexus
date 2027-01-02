package dev.hridaya.kubenexus.domain.settings

class SetThemeModeUseCase(
    private val repository: ThemePreferencesRepository,
) {
    suspend operator fun invoke(mode: ThemeMode) = repository.setThemeMode(mode)
}
