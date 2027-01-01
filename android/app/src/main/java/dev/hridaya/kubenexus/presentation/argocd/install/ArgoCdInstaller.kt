package dev.hridaya.kubenexus.presentation.argocd.install

import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.google.android.play.core.ktx.bytesDownloaded
import com.google.android.play.core.ktx.errorCode
import com.google.android.play.core.ktx.moduleNames
import com.google.android.play.core.ktx.requestInstall
import com.google.android.play.core.ktx.requestProgressFlow
import com.google.android.play.core.ktx.status
import com.google.android.play.core.ktx.totalBytesToDownload
import com.google.android.play.core.splitinstall.SplitInstallException
import com.google.android.play.core.splitinstall.SplitInstallManager
import com.google.android.play.core.splitinstall.SplitInstallManagerFactory
import com.google.android.play.core.splitinstall.model.SplitInstallErrorCode
import com.google.android.play.core.splitinstall.model.SplitInstallSessionStatus
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.security.LogSanitizer
import dev.hridaya.kubenexus.presentation.common.AppMessenger
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.uiText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

private const val TAG = "$APP_LOG_TAG_PREFIX/ArgoCdInstaller"

/** Where installing [ArgoCdModule] stands. */
sealed interface ArgoCdInstall {
    data object NotInstalled : ArgoCdInstall
    data object RestartNeeded : ArgoCdInstall

    sealed interface Running : ArgoCdInstall
    data object Waiting : Running

    /** [progress] is from 0 to 1. */
    data class Downloading(val progress: Float) : Running
    data object Installing : Running
}

/** Installs [ArgoCdModule] from Google Play while the rest of the app stays in use. */
@Stable
class ArgoCdInstaller(
    private val manager: SplitInstallManager,
    private val messenger: AppMessenger,
    private val scope: CoroutineScope,
    private val confirmation: ActivityResultLauncher<IntentSenderRequest>,
) {
    var state by mutableStateOf(
        if (isInstalled()) ArgoCdInstall.RestartNeeded else ArgoCdInstall.NotInstalled,
    )
        private set

    private fun isInstalled() = ArgoCdModule.NAME in manager.installedModules

    fun install() {
        state = ArgoCdInstall.Waiting
        scope.launch {
            runCatching {
                manager.requestInstall(modules = listOf(ArgoCdModule.NAME))
                // Play starts no session for a module it already installed.
                if (isInstalled()) finish()
            }.onFailure { cause ->
                if (cause is CancellationException) throw cause
                Log.w(TAG, "Install failed: ${LogSanitizer.sanitize(cause.message)}")
                fail((cause as? SplitInstallException)?.errorCode)
            }
        }
    }

    suspend fun followProgress() {
        manager.requestProgressFlow()
            .filter { ArgoCdModule.NAME in it.moduleNames }
            .catch { Log.w(TAG, "Progress failed: ${LogSanitizer.sanitize(it.message)}") }
            .collect { session ->
                when (session.status) {
                    SplitInstallSessionStatus.INSTALLED -> finish()
                    SplitInstallSessionStatus.FAILED -> fail(session.errorCode)
                    else -> {
                        state = argoCdInstall(
                            status = session.status,
                            downloaded = session.bytesDownloaded,
                            total = session.totalBytesToDownload,
                        )
                        if (session.status == SplitInstallSessionStatus.REQUIRES_USER_CONFIRMATION) {
                            manager.startConfirmationDialogForResult(session, confirmation)
                        }
                    }
                }
            }
    }

    // Play also reports sessions that ended earlier, which are no news.
    private fun finish() {
        if (state is ArgoCdInstall.Running) {
            messenger.show(uiText(R.string.argocd_is_installed_tap), long = true)
        }
        state = ArgoCdInstall.RestartNeeded
    }

    private fun fail(errorCode: Int?) {
        if (state is ArgoCdInstall.Running) messenger.show(installFailure(errorCode), long = true)
        state = ArgoCdInstall.NotInstalled
    }
}

/** Null where Argo CD is ready to open. */
val LocalArgoCdInstaller = staticCompositionLocalOf<ArgoCdInstaller?> { null }

@Composable
fun rememberArgoCdInstaller(messenger: AppMessenger): ArgoCdInstaller? {
    if (ArgoCdModule.isLoaded) return null
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val confirmation =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {}
    val installer = remember(messenger) {
        ArgoCdInstaller(
            manager = SplitInstallManagerFactory.create(context.applicationContext),
            messenger = messenger,
            scope = scope,
            confirmation = confirmation,
        )
    }
    LaunchedEffect(installer) { installer.followProgress() }
    return installer
}

/** The state for a [status] that is neither installed nor failed. */
internal fun argoCdInstall(status: Int, downloaded: Long, total: Long): ArgoCdInstall =
    when (status) {
        SplitInstallSessionStatus.PENDING,
        SplitInstallSessionStatus.REQUIRES_USER_CONFIRMATION,
            -> ArgoCdInstall.Waiting

        SplitInstallSessionStatus.DOWNLOADING ->
            ArgoCdInstall.Downloading(if (total > 0) downloaded.toFloat() / total else 0f)

        SplitInstallSessionStatus.DOWNLOADED,
        SplitInstallSessionStatus.INSTALLING,
            -> ArgoCdInstall.Installing

        else -> ArgoCdInstall.NotInstalled
    }

private fun installFailure(errorCode: Int?): UiText = when (errorCode) {
    SplitInstallErrorCode.NETWORK_ERROR ->
        uiText(R.string.argocd_couldnt_reach_google_play_check)

    SplitInstallErrorCode.INSUFFICIENT_STORAGE ->
        uiText(R.string.argocd_not_enough_storage_to_install)

    SplitInstallErrorCode.API_NOT_AVAILABLE,
    SplitInstallErrorCode.PLAY_STORE_NOT_FOUND,
        -> uiText(R.string.argocd_this_device_cant_install_argo)

    SplitInstallErrorCode.APP_NOT_OWNED ->
        uiText(R.string.argocd_install_kubenexus_from_google_play)

    else -> uiText(R.string.argocd_google_play_couldnt_install_argo)
}
