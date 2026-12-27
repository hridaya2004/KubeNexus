package dev.hridaya.kubenexus

import android.R as AndroidR
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.hridaya.kubenexus.core.di.ApplicationScope
import dev.hridaya.kubenexus.domain.settings.ObserveThemeSettingsUseCase
import dev.hridaya.kubenexus.domain.settings.SetAmoledDarkUseCase
import dev.hridaya.kubenexus.domain.settings.SetDynamicColorUseCase
import dev.hridaya.kubenexus.domain.settings.SetThemeModeUseCase
import dev.hridaya.kubenexus.presentation.clusters.ClustersViewModel
import dev.hridaya.kubenexus.presentation.main.LaunchRequest
import dev.hridaya.kubenexus.presentation.main.MainScreen
import dev.hridaya.kubenexus.presentation.main.toLaunchRequest
import dev.hridaya.kubenexus.presentation.update.InAppUpdate
import dev.hridaya.kubenexus.presentation.widget.WidgetUpdater
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.LocalAmoledDark
import dev.hridaya.kubenexus.ui.theme.LocalDynamicColor
import dev.hridaya.kubenexus.ui.theme.LocalOnAmoledDarkChange
import dev.hridaya.kubenexus.ui.theme.LocalOnDynamicColorChange
import dev.hridaya.kubenexus.ui.theme.LocalOnThemeModeChange
import dev.hridaya.kubenexus.ui.theme.LocalThemeMode
import dev.hridaya.kubenexus.ui.theme.applyToSystem
import dev.hridaya.kubenexus.ui.theme.isDark
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var observeThemeSettings: ObserveThemeSettingsUseCase

    @Inject
    lateinit var setThemeMode: SetThemeModeUseCase

    @Inject
    lateinit var setAmoledDark: SetAmoledDarkUseCase

    @Inject
    lateinit var setDynamicColor: SetDynamicColorUseCase

    @Inject
    lateinit var widgetUpdater: WidgetUpdater

    @Inject
    @ApplicationScope
    lateinit var applicationScope: CoroutineScope

    private val clustersViewModel: ClustersViewModel by viewModels()

    private var launchRequest by mutableStateOf<LaunchRequest?>(null)

    @Volatile
    private var isThemeLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.enableEdgeToEdge(window)
        matchBarIcons(isDark = resources.configuration.isNightModeActive)
        keepSystemSplashWhileLoading()
        // A recreated activity has already acted on the intent it still holds.
        if (savedInstanceState == null) launchRequest = intent.toLaunchRequest()

        val themeSettings = observeThemeSettings()
        // Android remembers the app's theme once told, but a choice saved before it was ever
        // told still has to be handed over.
        lifecycleScope.launch { themeSettings.first().mode.applyToSystem(this@MainActivity) }

        setContent {
            val loadedSettings by themeSettings.collectAsStateWithLifecycle(initialValue = null)
            val stored = loadedSettings ?: return@setContent
            SideEffect { isThemeLoaded = true }

            // A new choice applies straight away and is saved in the background, rather than
            // waiting for the preferences write to finish before the screen changes.
            var themeMode by rememberSaveable(stored.mode) { mutableStateOf(stored.mode) }
            var isAmoledDark by rememberSaveable(stored.isAmoledDark) { mutableStateOf(stored.isAmoledDark) }
            var isDynamicColor by rememberSaveable(stored.isDynamicColor) { mutableStateOf(stored.isDynamicColor) }

            // The activity is not recreated on uiMode changes, so the bar icons follow the
            // app theme from here.
            val isDark = themeMode.isDark()
            LaunchedEffect(isDark) { matchBarIcons(isDark) }

            CompositionLocalProvider(
                LocalThemeMode provides themeMode,
                LocalOnThemeModeChange provides { newMode ->
                    themeMode = newMode
                    newMode.applyToSystem(this@MainActivity)
                    lifecycleScope.launch { setThemeMode(newMode) }
                },
                LocalAmoledDark provides isAmoledDark,
                LocalOnAmoledDarkChange provides { newAmoled ->
                    isAmoledDark = newAmoled
                    lifecycleScope.launch { setAmoledDark(newAmoled) }
                },
                LocalDynamicColor provides isDynamicColor,
                LocalOnDynamicColorChange provides { newDynamic ->
                    isDynamicColor = newDynamic
                    lifecycleScope.launch { setDynamicColor(newDynamic) }
                },
            ) {
                KubeNexusTheme(
                    themeMode = themeMode,
                    amoledDark = isAmoledDark,
                    dynamicColor = isDynamicColor,
                ) {
                    MainScreen(
                        clustersViewModel = clustersViewModel,
                        launchRequest = launchRequest,
                        onLaunchRequestHandled = { launchRequest = null },
                    )
                    InAppUpdate()
                }
            }
        }
    }

    /** The widgets follow what was changed in the app, such as the active cluster or the theme. */
    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        applicationScope.launch {
            widgetUpdater.update()
            widgetUpdater.updatePreviews()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        launchRequest = intent.toLaunchRequest()
    }

    /** Light bar icons on a dark theme, dark ones on a light theme. */
    private fun matchBarIcons(isDark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
    }

    /**
     * Keeps the system splash screen (the launcher icon on the window background, shown by
     * Android 12+) up until the saved clusters are known, instead of following it with a
     * second, in-app splash. Capped, so a stuck load can never hold the app on the splash.
     */
    private fun keepSystemSplashWhileLoading() {
        val startedAt = SystemClock.uptimeMillis()
        val content: View = findViewById(AndroidR.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    val isReady = (isThemeLoaded && !clustersViewModel.uiState.value.isLoading) ||
                        SystemClock.uptimeMillis() - startedAt > MAX_SPLASH_MS
                    if (isReady) content.viewTreeObserver.removeOnPreDrawListener(this)
                    return isReady
                }
            },
        )
    }

    private companion object {
        const val MAX_SPLASH_MS = 1_500L
    }
}
