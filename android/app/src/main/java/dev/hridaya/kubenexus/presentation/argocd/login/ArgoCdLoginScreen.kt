package dev.hridaya.kubenexus.presentation.argocd.login

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppSecureTextField
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.presentation.common.components.DetailTopBar
import dev.hridaya.kubenexus.presentation.common.components.ErrorBanner
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.IconTile
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.common.components.SectionTitle
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup
import dev.hridaya.kubenexus.presentation.common.components.TileColors
import dev.hridaya.kubenexus.presentation.common.rememberLocalNetworkPermissionRequest
import dev.hridaya.kubenexus.presentation.settings.components.PreferenceSwitchItem
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme
import kotlinx.coroutines.launch

@Composable
fun ArgoCdLoginRoute(
    viewModel: ArgoCdLoginViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messenger = LocalAppMessenger.current
    val scope = rememberCoroutineScope()
    var isAsking by remember { mutableStateOf(false) }
    val askForLocalNetwork = rememberLocalNetworkPermissionRequest {
        viewModel.onAction(ArgoCdLoginUiAction.Submit)
        isAsking = false
    }

    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is ArgoCdLoginUiEffect.OpenBrowser -> try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, effect.url.toUri()))
                } catch (_: ActivityNotFoundException) {
                    viewModel.onAction(ArgoCdLoginUiAction.Cancel)
                    messenger.show("No browser to sign in with")
                }
            }
        }
    }

    ArgoCdLoginScreen(
        uiState = uiState.copy(isConnecting = uiState.isConnecting || isAsking),
        onAction = { action ->
            if (action == ArgoCdLoginUiAction.Submit) {
                isAsking = true
                val address = uiState.address.trim().substringAfter("://")
                scope.launch { askForLocalNetwork("https://$address") }
            } else {
                viewModel.onAction(action)
            }
        },
        onNavigateBack = onNavigateBack,
        modifier = modifier,
    )
}

@Composable
fun ArgoCdLoginScreen(
    uiState: ArgoCdLoginUiState,
    onAction: (ArgoCdLoginUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val editable = !uiState.isConnecting
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopBar(title = "Argo CD", subtitle = "Sign in", onNavigateBack = onNavigateBack)
        },
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            LoginHero()

            AnimatedPresence(uiState.error) { message ->
                ErrorBanner(
                    message = message,
                    onDismiss = { onAction(ArgoCdLoginUiAction.DismissError) },
                )
            }

            AppTextField(
                value = uiState.address,
                onValueChange = { onAction(ArgoCdLoginUiAction.AddressChanged(it)) },
                label = { Text("Server") },
                placeholder = { Text("argocd.example.com") },
                keyboardOptions = PLAIN_TEXT.copy(keyboardType = KeyboardType.Uri),
                singleLine = true,
                enabled = editable,
                modifier = Modifier.fillMaxWidth(),
            )

            PreferenceSwitchItem(
                icon = AppIcons.Outlined.WarningAmber,
                title = "Skip certificate check",
                subtitle = "Only for a self-signed server you trust",
                checked = uiState.skipTlsVerification,
                enabled = editable,
                onCheckedChange = { onAction(ArgoCdLoginUiAction.SkipTlsVerificationChanged(it)) },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
            )

            SectionTitle(text = "Sign in with")
            SingleChoiceButtonGroup(
                options = LoginMethod.entries,
                selected = uiState.method,
                label = { it.label },
                onSelect = { if (editable) onAction(ArgoCdLoginUiAction.SelectMethod(it)) },
                buttonSize = ToggleButtonSize.Medium,
            )

            Credentials(uiState = uiState, onAction = onAction, enabled = editable)

            LargeActionButton(
                text = when {
                    !uiState.isConnecting -> "Sign in"
                    uiState.method == LoginMethod.Sso -> "Waiting for the browser"
                    else -> "Signing in"
                },
                onClick = { onAction(ArgoCdLoginUiAction.Submit) },
                icon = AppIcons.Outlined.Lock,
                enabled = editable && uiState.address.isNotBlank(),
                loading = uiState.isConnecting,
            )
            if (uiState.isConnecting) {
                OutlinedButton(
                    onClick = { onAction(ArgoCdLoginUiAction.Cancel) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Cancel") }
            }
        }
    }
}

@Composable
private fun LoginHero() {
    HeroCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            IconTile(
                icon = AppIcons.Outlined.Hub,
                colors = TileColors(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.onPrimary,
                ),
                size = 56.dp,
            )
            Column {
                Text(
                    text = "Connect Argo CD",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                Text(
                    text = "The sign-in is encrypted and stays on this device",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Credentials(
    uiState: ArgoCdLoginUiState,
    onAction: (ArgoCdLoginUiAction) -> Unit,
    enabled: Boolean,
) {
    when (uiState.method) {
        LoginMethod.Sso -> Hint(
            "Opens your identity provider in the browser. It has to allow the redirect the " +
                    "argocd command line uses, http://localhost:8085/auth/callback.",
        )

        LoginMethod.Password -> {
            AppTextField(
                value = uiState.username,
                onValueChange = { onAction(ArgoCdLoginUiAction.UsernameChanged(it)) },
                label = { Text("Username") },
                placeholder = { Text("admin") },
                keyboardOptions = PLAIN_TEXT,
                singleLine = true,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            AppSecureTextField(
                value = uiState.password,
                onValueChange = { onAction(ArgoCdLoginUiAction.PasswordChanged(it)) },
                label = "Password",
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            Hint("Your password is not stored, only the session it opens.")
        }

        LoginMethod.Token -> {
            AppSecureTextField(
                value = uiState.token,
                onValueChange = { onAction(ArgoCdLoginUiAction.TokenChanged(it)) },
                label = "Token",
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            Hint("Made with argocd account generate-token. Signing out does not revoke it.")
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** Autocorrect would rewrite addresses and names as they are typed. */
private val PLAIN_TEXT = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
)

@PreviewScreenSizes
@Composable
private fun ArgoCdLoginScreenPreview() {
    KubeNexusTheme {
        ArgoCdLoginScreen(
            uiState = ArgoCdLoginUiState(
                address = "argocd.example.com",
                method = LoginMethod.Password,
                error = "Invalid username or password",
            ),
            onAction = {},
            onNavigateBack = {},
        )
    }
}
