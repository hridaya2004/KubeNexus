package dev.hridaya.kubenexus.presentation.argocd.install

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ResourcePreferenceCard
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlin.math.roundToInt
import kotlin.system.exitProcess

/** Opens Argo CD, or installs it first where it is an on-demand module. */
@Composable
fun ArgoCdEntry(onOpen: () -> Unit) {
    val context = LocalContext.current
    val installer = LocalArgoCdInstaller.current
    var showsRestart by rememberSaveable { mutableStateOf(false) }

    ArgoCdCard(
        install = installer?.state,
        onClick = {
            when (installer?.state) {
                null -> onOpen()
                ArgoCdInstall.NotInstalled -> installer.install()
                ArgoCdInstall.RestartNeeded -> showsRestart = true
                is ArgoCdInstall.Running -> Unit
            }
        },
    )

    if (showsRestart) {
        AlertDialog(
            onDismissRequest = { showsRestart = false },
            title = { Text(stringResource(R.string.argocd_restart_kubenexus_question)) },
            text = { Text(stringResource(R.string.argocd_argo_cd_is_ready_after)) },
            confirmButton = {
                TextButton(onClick = { restart(context) }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.common_restart_now))
                }
            },
            dismissButton = {
                TextButton(onClick = { showsRestart = false }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.common_later))
                }
            },
        )
    }
}

/** [install] is null once Argo CD can be opened. */
@Composable
private fun ArgoCdCard(install: ArgoCdInstall?, onClick: () -> Unit) {
    ResourcePreferenceCard(
        title = stringResource(R.string.argocd_argo_cd),
        subtitle = when (install) {
            null, ArgoCdInstall.NotInstalled ->
                stringResource(R.string.common_watch_sync_and_roll_back)

            ArgoCdInstall.Waiting -> stringResource(R.string.argocd_waiting_for_google_play)
            is ArgoCdInstall.Downloading -> stringResource(
                R.string.argocd_downloading_percent,
                (install.progress * 100).roundToInt(),
            )

            ArgoCdInstall.Installing -> stringResource(R.string.argocd_installing)
            ArgoCdInstall.RestartNeeded -> stringResource(R.string.argocd_installed_tap_to_restart_and)
        },
        icon = null,
        // Never tinted, see legal/TRADEMARK-NOTICE.md.
        leading = {
            Image(
                painter = painterResource(R.drawable.argocd),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )
        },
        trailing = {
            when (install) {
                null -> Icon(AppIcons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                ArgoCdInstall.NotInstalled -> Icon(
                    AppIcons.Outlined.FileDownload,
                    contentDescription = stringResource(R.string.argocd_install_from_google_play),
                )

                ArgoCdInstall.RestartNeeded -> Icon(AppIcons.Outlined.RestartAlt, contentDescription = null)
                is ArgoCdInstall.Running -> Unit
            }
        },
        footer = (install as? ArgoCdInstall.Running)?.let { { InstallProgress(it) } },
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
    )
}

@Composable
private fun InstallProgress(install: ArgoCdInstall.Running) {
    val modifier = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp)
    if (install is ArgoCdInstall.Downloading) {
        LinearProgressIndicator(progress = { install.progress }, modifier = modifier)
    } else {
        LinearProgressIndicator(modifier = modifier)
    }
}

private fun restart(context: Context) {
    val launcher = context.packageManager.getLaunchIntentForPackage(context.packageName)
    context.startActivity(Intent.makeRestartActivityTask(launcher?.component))
    exitProcess(0)
}

@Preview
@Composable
private fun ArgoCdCardPreview() {
    KubeNexusTheme {
        ArgoCdCard(install = ArgoCdInstall.Downloading(0.4f), onClick = {})
    }
}
