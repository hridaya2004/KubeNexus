package dev.hridaya.kubenexus.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hridaya.kubenexus.domain.logs.DetectLogPasteServerUseCase
import dev.hridaya.kubenexus.domain.logs.LogPasteSettings
import dev.hridaya.kubenexus.domain.logs.ObserveLogPasteSettingsUseCase
import dev.hridaya.kubenexus.domain.logs.SaveLogPasteSettingsUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observeLogPasteSettings: ObserveLogPasteSettingsUseCase,
    private val detectServer: DetectLogPasteServerUseCase,
    private val saveSettings: SaveLogPasteSettingsUseCase,
) : ViewModel() {

    val logPasteSettings: StateFlow<LogPasteSettings> =
        observeLogPasteSettings().stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            LogPasteSettings.DEFAULT,
        )

    suspend fun detectLogPasteServer(host: String) = detectServer(host)

    fun saveLogPasteSettings(settings: LogPasteSettings) {
        viewModelScope.launch { saveSettings(settings) }
    }
}
