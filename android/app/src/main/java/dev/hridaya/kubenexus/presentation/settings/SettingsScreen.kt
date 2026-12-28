package dev.hridaya.kubenexus.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.BuildConfig
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.result.AppError
import dev.hridaya.kubenexus.core.common.result.Result
import dev.hridaya.kubenexus.domain.logs.LogPasteProvider
import dev.hridaya.kubenexus.domain.logs.LogPasteSettings
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.OnTabReselect
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.TileColors
import dev.hridaya.kubenexus.presentation.common.components.collapsedAppBarScrollBehavior
import dev.hridaya.kubenexus.presentation.common.openUrl
import dev.hridaya.kubenexus.presentation.common.withConfirmHaptic
import dev.hridaya.kubenexus.presentation.settings.components.AboutHero
import dev.hridaya.kubenexus.presentation.settings.components.AppColorPreferenceWidget
import dev.hridaya.kubenexus.presentation.settings.components.AppThemeModePreferenceWidget
import dev.hridaya.kubenexus.presentation.settings.components.LogPasteProviderDialog
import dev.hridaya.kubenexus.presentation.settings.components.ModuleInfo
import dev.hridaya.kubenexus.presentation.settings.components.ModuleItem
import dev.hridaya.kubenexus.presentation.settings.components.PreferenceNavigationItem
import dev.hridaya.kubenexus.presentation.settings.components.PreferenceSwitchItem
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import dev.hridaya.kubenexus.ui.theme.LocalAmoledDark
import dev.hridaya.kubenexus.ui.theme.LocalDynamicColor
import dev.hridaya.kubenexus.ui.theme.LocalOnAmoledDarkChange
import dev.hridaya.kubenexus.ui.theme.LocalOnDynamicColorChange
import dev.hridaya.kubenexus.ui.theme.LocalOnThemeModeChange
import dev.hridaya.kubenexus.ui.theme.LocalThemeMode
import dev.hridaya.kubenexus.ui.theme.appBarColors
import dev.hridaya.kubenexus.ui.theme.isDark

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onNavigateToLogcat: () -> Unit = {},
    onNavigateToOpenSourceLicenses: () -> Unit = {},
    onClearCachedData: () -> Unit = {},
    logPasteSettings: LogPasteSettings = LogPasteSettings.DEFAULT,
    onLogPasteSettingsChange: (LogPasteSettings) -> Unit = {},
    onDetectLogPasteServer: suspend (host: String) -> Result<LogPasteProvider> = {
        Result.Error(AppError.Validation("Unavailable"))
    },
) {
    val context = LocalContext.current
    val messenger = LocalAppMessenger.current
    val colors = MaterialTheme.colorScheme
    var isConfirmingClearCache by rememberSaveable { mutableStateOf(false) }

    if (isConfirmingClearCache) {
        AlertDialog(
            onDismissRequest = { isConfirmingClearCache = false },
            title = { Text(stringResource(R.string.settings_clear_cached_cluster_data_question)) },
            text = { Text(stringResource(R.string.settings_your_clusters_and_credentials_are)) },
            confirmButton = {
                TextButton(
                    onClick = withConfirmHaptic {
                        isConfirmingClearCache = false
                        onClearCachedData()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.common_clear)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { isConfirmingClearCache = false },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
    var isChoosingProvider by rememberSaveable { mutableStateOf(false) }
    if (isChoosingProvider) {
        LogPasteProviderDialog(
            settings = logPasteSettings,
            onDetect = onDetectLogPasteServer,
            onSave = {
                onLogPasteSettingsChange(it)
                isChoosingProvider = false
            },
            onDismiss = { isChoosingProvider = false },
        )
    }
    val currentThemeMode = LocalThemeMode.current
    val onThemeModeChange = LocalOnThemeModeChange.current
    val isAmoledDark = LocalAmoledDark.current
    val onAmoledDarkChange = LocalOnAmoledDarkChange.current

    val isDark = currentThemeMode.isDark()

    val scrollBehavior = collapsedAppBarScrollBehavior(
        TopAppBarDefaults.LargeFlexibleAppBarWithoutSubtitleExpandedHeight,
    )
    val listState = rememberLazyListState()
    OnTabReselect {
        listState.animateScrollToItem(0)
    }
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.common_settings),
                    )
                },
                colors = appBarColors(),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item {
                SegmentedListSection(title = stringResource(R.string.settings_theme)) {
                    AppThemeModePreferenceWidget(
                        value = currentThemeMode,
                        onItemClick = onThemeModeChange,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    AppColorPreferenceWidget(
                        dynamicColor = LocalDynamicColor.current,
                        onDynamicColorChange = LocalOnDynamicColorChange.current,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    PreferenceSwitchItem(
                        icon = AppIcons.Outlined.Contrast,
                        title = stringResource(R.string.settings_pure_black),
                        subtitle = stringResource(R.string.settings_saves_battery_on_oled_screens),
                        checked = isAmoledDark && isDark,
                        enabled = isDark,
                        onCheckedChange = onAmoledDarkChange,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    )
                }
            }

            item {
                SegmentedListSection(title = stringResource(R.string.settings_diagnostics)) {
                    PreferenceNavigationItem(
                        icon = AppIcons.Outlined.BugReport,
                        title = stringResource(R.string.common_logcat),
                        onClick = onNavigateToLogcat,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    )
                    PreferenceNavigationItem(
                        icon = AppIcons.Outlined.CloudUpload,
                        title = stringResource(R.string.settings_log_upload_service),
                        subtitle = logPasteSettings.selected.host,
                        onClick = { isChoosingProvider = true },
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                    )
                }
            }

            item {
                SegmentedListSection(title = stringResource(R.string.common_data)) {
                    PreferenceNavigationItem(
                        icon = AppIcons.Outlined.DeleteSweep,
                        iconColors = TileColors(colors.errorContainer, colors.onErrorContainer),
                        title = stringResource(R.string.settings_clear_cached_cluster_data),
                        onClick = { isConfirmingClearCache = true },
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                    )
                }
            }

            item {
                val modules = listOf(
                    ModuleInfo(
                        title = stringResource(R.string.settings_android_app),
                        subtitle = "dev.hridaya.kubenexus",
                        version = BuildConfig.APP_COMMIT_SHA,
                        icon = AppIcons.Outlined.Android,
                    ),
                    ModuleInfo(
                        title = "libghostty",
                        subtitle = stringResource(R.string.settings_ghostty_vt_engine),
                        version = BuildConfig.LIBGHOSTTY_COMMIT_SHA,
                        icon = AppIcons.Outlined.Terminal,
                    ),
                    ModuleInfo(
                        title = "kubernetes/client-go",
                        subtitle = stringResource(R.string.settings_kubernetes_go_client_library),
                        version = BuildConfig.CLIENT_GO_VERSION,
                        icon = AppIcons.Outlined.Hub,
                    ),
                    ModuleInfo(
                        title = "argoproj/argo-cd",
                        subtitle = stringResource(R.string.settings_argo_cd_go_client_library),
                        version = BuildConfig.ARGOCD_VERSION,
                        icon = AppIcons.Outlined.Hub,
                    ),
                    ModuleInfo(
                        title = "k8s-engine",
                        subtitle = stringResource(R.string.settings_go_wrapper_around_client_go),
                        version = BuildConfig.GO_CORE_COMMIT_SHA,
                        icon = AppIcons.Outlined.DataObject,
                    ),
                )
                SegmentedListSection(title = stringResource(R.string.settings_modules_versions)) {
                    modules.forEachIndexed { index, module ->
                        ModuleItem(
                            module = module,
                            shapes = ListItemDefaults.segmentedShapes(
                                index = index,
                                count = modules.size,
                            ),
                        )
                    }
                }
            }

            item {
                SegmentedListSection(title = stringResource(R.string.settings_about)) {
                    AboutHero(
                        versionName = BuildConfig.VERSION_NAME,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    PreferenceNavigationItem(
                        icon = AppIcons.Outlined.Gavel,
                        title = stringResource(R.string.common_open_source_licenses),
                        onClick = onNavigateToOpenSourceLicenses,
                        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 4),
                    )
                    PreferenceNavigationItem(
                        icon = AppIcons.Outlined.PrivacyTip,
                        title = stringResource(R.string.settings_privacy_policy),
                        onClick = { context.openUrl(PRIVACY_POLICY_URL, messenger) },
                        shapes = ListItemDefaults.segmentedShapes(index = 1, count = 4),
                    )
                    PreferenceNavigationItem(
                        icon = ImageVector.vectorResource(R.drawable.github),
                        title = stringResource(R.string.settings_github),
                        onClick = { context.openUrl(SOURCE_CODE_URL, messenger) },
                        shapes = ListItemDefaults.segmentedShapes(index = 2, count = 4),
                    )
                    PreferenceNavigationItem(
                        icon = AppIcons.Outlined.Send,
                        title = stringResource(R.string.settings_send_feedback),
                        onClick = { context.openUrl(FEEDBACK_URL, messenger) },
                        shapes = ListItemDefaults.segmentedShapes(index = 3, count = 4),
                    )
                }
            }

            item {
                // Both marks belong to others; KubeNexus is independent. See legal/TRADEMARK-NOTICE.md.
                Text(
                    text = stringResource(R.string.settings_kubenexus_is_an_independent_app),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/** The published policy, the same URL entered in Play Console. */
private const val PRIVACY_POLICY_URL =
    "https://github.com/hridaya2004/kubenexus/blob/main/legal/PRIVACY-POLICY.md"

private const val SOURCE_CODE_URL = "https://github.com/hridaya2004/kubenexus"

private val FEEDBACK_URL =
    if (BuildConfig.PLAY_RELEASE) {
        "https://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}"
    } else {
        "$SOURCE_CODE_URL/issues"
    }

@PreviewScreenSizes
@Composable
private fun SettingsScreenPreview() {
    KubeNexusTheme {
        SettingsScreen()
    }
}
