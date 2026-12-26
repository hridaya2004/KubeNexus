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
import androidx.compose.ui.res.stringResource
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
import dev.hridaya.kubenexus.presentation.common.uiText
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
                    messenger.show(uiText(R.string.argocd_no_browser_to_sign_in))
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
    val isEditable = !uiState.isConnecting
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            DetailTopBar(
                title = stringResource(R.string.argocd_argo_cd),
                subtitle = stringResource(R.string.argocd_sign_in),
                onNavigateBack = onNavigateBack,
            )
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
                label = { Text(stringResource(R.string.argocd_server)) },
                placeholder = { Text(stringResource(R.string.argocd_argocd_example_com)) },
                keyboardOptions = PLAIN_TEXT.copy(keyboardType = KeyboardType.Uri),
                singleLine = true,
                enabled = isEditable,
                modifier = Modifier.fillMaxWidth(),
            )

            if (uiState.options != null) {
                SectionTitle(text = stringResource(R.string.argocd_sign_in_with))
                SingleChoiceButtonGroup(
                    options = uiState.methods,
                    selected = uiState.method,
                    label = { stringResource(it.label) },
                    onSelect = { if (isEditable) onAction(ArgoCdLoginUiAction.SelectMethod(it)) },
                    buttonSize = ToggleButtonSize.Medium,
                )

                Credentials(uiState = uiState, onAction = onAction, enabled = isEditable)
            }

            LargeActionButton(
                text = when {
                    uiState.options == null ->
                        stringResource(
                            if (uiState.isConnecting) R.string.argocd_checking_the_server else R.string.argocd_continue,
                        )

                    uiState.method == LoginMethod.Sso ->
                        if (uiState.isConnecting) {
                            stringResource(R.string.argocd_waiting_for_the_browser)
                        } else {
                            uiState.options.ssoLabel ?: stringResource(R.string.argocd_sign_in)
                        }

                    !uiState.isConnecting -> stringResource(R.string.argocd_sign_in)
                    else -> stringResource(R.string.argocd_signing_in)
                },
                onClick = { onAction(ArgoCdLoginUiAction.Submit) },
                icon = AppIcons.Outlined.Lock,
                enabled = isEditable && uiState.address.isNotBlank(),
                loading = uiState.isConnecting,
            )
            if (uiState.isConnecting) {
                OutlinedButton(
                    onClick = { onAction(ArgoCdLoginUiAction.Cancel) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.common_cancel)) }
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
            Text(
                stringResource(
                    if (hasChanged) {
                        R.string.argocd_this_servers_certificate_has_changed
                    } else {
                        R.string.argocd_do_you_trust_this_server_question
                    },
                ),
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(
                    if (hasChanged) {
                        stringResource(R.string.argocd_it_may_have_been_renewed)
                    } else {
                        stringResource(R.string.argocd_its_certificate_cant_be_verified)
                    },
                )
                Text(
                    text = stringResource(R.string.argocd_sha_256_fingerprint),
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                Text(text = fingerprint, fontFamily = FontFamily.Monospace)
                Text(stringResource(R.string.argocd_compare_it_with_the_certificate))
            }
        },
        confirmButton = {
            TextButton(onClick = onTrust, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.argocd_trust))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.common_cancel))
            }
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
                contentDescription = stringResource(R.string.argocd_argo_cd),
                modifier = Modifier
                    .size(64.dp)
                    .clickable(
                        onClickLabel = stringResource(R.string.argocd_open_the_projects_page),
                        role = Role.Button,
                        onClick = onOpenProjectPage,
                    ),
            )
            Column {
                Text(
                    text = stringResource(R.string.argocd_connect_argo_cd),
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                )
                Text(
                    text = stringResource(R.string.argocd_the_sign_in_is_encrypted),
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
            if (uiState.options?.isSsoForWebOnly == true) {
                Callout(
                    title = stringResource(R.string.argocd_sso_may_not_work_in),
                    text = stringResource(R.string.argocd_this_server_only_has_sso),
                )
            }
            Hint(
                stringResource(R.string.argocd_opens_your_identity_provider_in),
            )
        }

        LoginMethod.Password -> {
            AppTextField(
                value = uiState.username,
                onValueChange = { onAction(ArgoCdLoginUiAction.UsernameChanged(it)) },
                label = { Text(stringResource(R.string.argocd_username)) },
                placeholder = { Text(stringResource(R.string.argocd_admin)) },
                keyboardOptions = PLAIN_TEXT,
                singleLine = true,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            AppSecureTextField(
                value = uiState.password,
                onValueChange = { onAction(ArgoCdLoginUiAction.PasswordChanged(it)) },
                label = stringResource(R.string.argocd_password),
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            Hint(stringResource(R.string.argocd_your_password_is_not_stored))
        }

        LoginMethod.Token -> {
            AppSecureTextField(
                value = uiState.token,
                onValueChange = { onAction(ArgoCdLoginUiAction.TokenChanged(it)) },
                label = stringResource(R.string.argocd_token),
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
            Hint(stringResource(R.string.argocd_made_with_argocd_account_generate))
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
                    isSsoForWebOnly = true,
                    hasPassword = true,
                ),
            ),
            onAction = {},
            onNavigateBack = {},
            onOpenProjectPage = {},
        )
    }
}
