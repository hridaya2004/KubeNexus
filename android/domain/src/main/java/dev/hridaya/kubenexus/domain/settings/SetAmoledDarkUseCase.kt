package dev.hridaya.kubenexus.domain.settings

class SetAmoledDarkUseCase(
    private val repository: ThemePreferencesRepository,
) {
    suspend operator fun invoke(enabled: Boolean) = repository.setAmoledDark(enabled)
}
