package dev.hridaya.kubenexus.presentation.argocd.install

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
    var showRestart by rememberSaveable { mutableStateOf(false) }

    ArgoCdCard(
        install = installer?.state,
        onClick = {
            when (installer?.state) {
                null -> onOpen()
                ArgoCdInstall.NotInstalled -> installer.install()
                ArgoCdInstall.RestartNeeded -> showRestart = true
                is ArgoCdInstall.Running -> Unit
            }
        },
    )

    if (showRestart) {
        AlertDialog(
            onDismissRequest = { showRestart = false },
            title = { Text("Restart KubeNexus?") },
            text = { Text("Argo CD is ready after a restart. Open port forwards and terminals will stop.") },
            confirmButton = {
                TextButton(onClick = { restart(context) }, shapes = ButtonDefaults.shapes()) {
                    Text("Restart now")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestart = false }, shapes = ButtonDefaults.shapes()) {
                    Text("Later")
                }
            },
        )
    }
}

/** [install] is null once Argo CD can be opened. */
@Composable
private fun ArgoCdCard(install: ArgoCdInstall?, onClick: () -> Unit) {
    ResourcePreferenceCard(
        title = "Argo CD",
        subtitle = when (install) {
            null -> "Watch, sync and roll back applications"
            ArgoCdInstall.NotInstalled ->
                "Watch, sync and roll back applications. Tap to install from Google Play."

            ArgoCdInstall.Waiting -> "Waiting for Google Play"
            is ArgoCdInstall.Downloading -> "Downloading, ${(install.progress * 100).roundToInt()}%"
            ArgoCdInstall.Installing -> "Installing"
            ArgoCdInstall.RestartNeeded -> "Installed. Tap to restart and use it."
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
        trailingIcon = when (install) {
            null -> AppIcons.AutoMirrored.Filled.KeyboardArrowRight
            ArgoCdInstall.RestartNeeded -> AppIcons.Outlined.RestartAlt
            else -> AppIcons.Outlined.FileDownload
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
