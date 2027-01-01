package dev.hridaya.kubenexus.presentation.update

import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.flowWithLifecycle
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.ktx.AppUpdateResult
import com.google.android.play.core.ktx.isFlexibleUpdateAllowed
import com.google.android.play.core.ktx.requestUpdateFlow
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.core.common.log.APP_LOG_TAG_PREFIX
import dev.hridaya.kubenexus.core.security.LogSanitizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private const val TAG = "$APP_LOG_TAG_PREFIX/InAppUpdate"

/**
 * Offers Play's flexible in-app update once per session, and asks to restart once it has
 * downloaded. Does nothing when the app was not installed from Play, which covers debug builds
 * and sideloaded APKs.
 */
@Composable
fun InAppUpdate() {
    val resources = LocalResources.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val manager = remember { AppUpdateManagerFactory.create(context.applicationContext) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {}

    var wasOffered by rememberSaveable { mutableStateOf(false) }
    var wasRestartDeclined by rememberSaveable { mutableStateOf(false) }
    var downloaded by remember { mutableStateOf<AppUpdateResult.Downloaded?>(null) }

    LaunchedEffect(manager, lifecycleOwner) {
        val updates = runCatching { manager.requestUpdateFlow() }
            .onFailure { Log.w(TAG, "In-app updates are unavailable: ${LogSanitizer.sanitize(it.message)}") }
            .getOrNull() ?: return@LaunchedEffect
        updates
            .flowWithLifecycle(lifecycleOwner.lifecycle, Lifecycle.State.STARTED)
            .catch {
                Log.w(
                    TAG,
                    "In-app update check failed: ${LogSanitizer.sanitize(it.message)}",
                )
            }
            .collect { result ->
                when (result) {
                    is AppUpdateResult.Available -> {
                        if (!wasOffered && result.updateInfo.isFlexibleUpdateAllowed) {
                            wasOffered = true
                            result.startFlexibleUpdate(launcher)
                        }
                    }

                    is AppUpdateResult.Downloaded -> downloaded = result
                    else -> Unit
                }
            }
    }

    val ready = downloaded
    if (ready != null && !wasRestartDeclined) {
        AlertDialog(
            onDismissRequest = { wasRestartDeclined = true },
            title = { Text(stringResource(R.string.update_update_ready)) },
            text = { Text(stringResource(R.string.update_restart_to_install_it)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            try {
                                ready.completeUpdate()
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                Log.w(
                                    TAG,
                                    "Completing the update failed: ${LogSanitizer.sanitize(e.message)}",
                                )
                                Toast.makeText(
                                    context,
                                    resources.getString(R.string.update_couldnt_restart),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(R.string.common_restart_now))
                }
            },
            dismissButton = {
                TextButton(onClick = { wasRestartDeclined = true }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.common_later))
                }
            },
        )
    }
}
