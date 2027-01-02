package dev.hridaya.kubenexus.domain.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ObserveThemeSettingsUseCase(
    private val repository: ThemePreferencesRepository,
) {
    operator fun invoke(): Flow<ThemeSettings> =
        combine(
            repository.getThemeModeStream(),
            repository.getAmoledDarkStream(),
            repository.getDynamicColorStream(),
            ::ThemeSettings,
        )
}
