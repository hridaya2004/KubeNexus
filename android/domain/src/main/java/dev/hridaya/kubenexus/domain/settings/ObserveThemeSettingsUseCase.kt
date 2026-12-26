package dev.hridaya.kubenexus.domain.settings

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ObserveThemeSettingsUseCase @Inject constructor(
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
