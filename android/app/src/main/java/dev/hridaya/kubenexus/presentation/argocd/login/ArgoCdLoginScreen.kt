package dev.hridaya.kubenexus.presentation.argocd.login

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSignInOptions
import dev.hridaya.kubenexus.presentation.common.LocalAppMessenger
import dev.hridaya.kubenexus.presentation.common.components.AnimatedPresence
import dev.hridaya.kubenexus.presentation.common.components.AppSecureTextField
import dev.hridaya.kubenexus.presentation.common.components.AppTextField
import dev.hridaya.kubenexus.presentation.common.components.DetailTopBar
import dev.hridaya.kubenexus.presentation.common.components.ErrorBanner
import dev.hridaya.kubenexus.presentation.common.components.HeroCard
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.common.components.SectionTitle
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup
import dev.hridaya.kubenexus.presentation.common.openUrl
import dev.hridaya.kubenexus.presentation.common.rememberLocalNetworkPermissionRequest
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

    LifecycleStartEffect(viewModel) {
        viewModel.onAction(ArgoCdLoginUiAction.VisibilityChanged(true))
        onStopOrDispose { viewModel.onAction(ArgoCdLoginUiAction.VisibilityChanged(false)) }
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
        onOpenProjectPage = { context.openUrl(PROJECT_PAGE_URL, messenger) },
        modifier = modifier,
    )
}

private const val PROJECT_PAGE_URL = "https://argoproj.github.io/cd/"

@Composable
fun ArgoCdLoginScreen(
    uiState: ArgoCdLoginUiState,
    onAction: (ArgoCdLoginUiAction) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenProjectPage: () -> Unit,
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
            LoginHero(onOpenProjectPage)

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

            if (uiState.options != null) {
                SectionTitle(text = "Sign in with")
                SingleChoiceButtonGroup(
                    options = uiState.methods,
                    selected = uiState.method,
                    label = { it.label },
                    onSelect = { if (editable) onAction(ArgoCdLoginUiAction.SelectMethod(it)) },
                    buttonSize = ToggleButtonSize.Medium,
                )

                Credentials(uiState = uiState, onAction = onAction, enabled = editable)
            }

            LargeActionButton(
                text = when {
                    uiState.options == null ->
                        if (uiState.isConnecting) "Checking the server" else "Continue"

                    uiState.method == LoginMethod.Sso ->
                        if (uiState.isConnecting) "Waiting for the browser"
                        else uiState.options.ssoLabel ?: "Sign in"

                    !uiState.isConnecting -> "Sign in"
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

    uiState.untrustedCertificate?.let { fingerprint ->
        CertificateDialog(
            fingerprint = fingerprint,
            hasChanged = uiState.trustedCertificate != null,
            onTrust = { onAction(ArgoCdLoginUiAction.TrustCertificate) },
            onDismiss = { onAction(ArgoCdLoginUiAction.DismissCertificate) },
        )
    }
}

@Composable
private fun CertificateDialog(
    fingerprint: String,
    hasChanged: Boolean,
    onTrust: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(AppIcons.Outlined.WarningAmber, contentDescription = null) },
        title = {
            Text(if (hasChanged) "This server's certificate has changed" else "Do you trust this server?")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(
                    if (hasChanged) {
                        "It may have been renewed, or something else may be answering in its place. " +
                                "Trust it only if you know why it changed."
                    } else {
                        "Its certificate can't be verified, which is usual for a self-signed one. " +
                                "KubeNexus will remember it and refuse any other."
                    },
                )
                Text(text = "SHA-256 fingerprint", style = MaterialTheme.typography.titleSmallEmphasized)
                Text(text = fingerprint, fontFamily = FontFamily.Monospace)
                Text("Compare it with the certificate your browser shows on a network you trust.")
            }
        },
        confirmButton = {
            TextButton(onClick = onTrust, shapes = ButtonDefaults.shapes()) { Text("Trust") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        },
    )
}

@Composable
private fun LoginHero(onOpenProjectPage: () -> Unit) {
    HeroCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // The logo may be shown as a link to its project, see legal/TRADEMARK-NOTICE.md.
            Image(
                painter = painterResource(R.drawable.argocd),
                contentDescription = "Argo CD",
                modifier = Modifier
                    .size(64.dp)
                    .clickable(
                        onClickLabel = "Open the project's page",
                        role = Role.Button,
                        onClick = onOpenProjectPage,
                    ),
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
        LoginMethod.Sso -> {
            if (uiState.options?.ssoForWebOnly == true) {
                Callout(
                    title = "SSO may not work in this app yet",
                    text = "This server only has SSO set up for its web page, and your identity " +
                            "provider may refuse an app that uses it. If so, an administrator can " +
                            "add a public client that allows http://localhost:8085/auth/callback " +
                            "and set it as cliClientID in Argo CD's oidc.config.",
                )
            }
            Hint(
                "Opens your identity provider in the browser, where passkeys work too. Come back " +
                        "here afterwards to finish, even if the page is still loading.",
            )
        }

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
private fun Callout(title: String, text: String) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Icon(AppIcons.Outlined.Info, contentDescription = null)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleSmallEmphasized)
                Text(text = text, style = MaterialTheme.typography.bodySmall)
            }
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
                options = ArgoCdSignInOptions(
                    ssoLabel = "Log in via Pocket ID",
                    ssoForWebOnly = true,
                    password = true,
                ),
            ),
            onAction = {},
            onNavigateBack = {},
            onOpenProjectPage = {},
        )
    }
}
