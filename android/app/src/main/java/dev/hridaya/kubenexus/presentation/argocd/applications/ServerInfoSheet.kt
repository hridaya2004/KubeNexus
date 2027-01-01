package dev.hridaya.kubenexus.presentation.argocd.applications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.argocd.ArgoCdAccountInfo
import dev.hridaya.kubenexus.domain.argocd.ArgoCdServer
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.presentation.clusters.serverAddress
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.components.DetachedBottomSheet
import dev.hridaya.kubenexus.presentation.common.components.IconTile
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.SpoilerText
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** Who is signed in to which server, and the way out. Shown once [info] has loaded or failed to. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ServerInfoSheet(
    session: ArgoCdSession,
    info: DetailState<ArgoCdAccountInfo>,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    DetachedBottomSheet(onDismissRequest = onDismiss) {
        ServerInfoContent(session, info, onSignOut)
    }
}

@Composable
private fun ServerInfoContent(
    session: ArgoCdSession,
    info: DetailState<ArgoCdAccountInfo>,
    onSignOut: () -> Unit,
) {
    val account = info.details
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = session.username,
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = listOfNotNull(stringResource(R.string.argocd_name), account?.serverVersion).joinToString(" "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        info.error?.let { error ->
            Text(
                text = withoutHost(error, session.server),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        InfoRows(session.server, account)
        LargeActionButton(
            text = stringResource(R.string.argocd_sign_out),
            onClick = onSignOut,
            icon = AppIcons.Outlined.PowerSettingsNew,
            colors = ButtonDefaults.filledTonalButtonColors(),
        )
    }
}

@Composable
private fun InfoRows(server: ArgoCdServer, account: ArgoCdAccountInfo?) {
    val rows = buildList<@Composable (Shape) -> Unit> {
        add { shape ->
            InfoRow(stringResource(R.string.argocd_server), AppIcons.Outlined.Dns, shape) {
                SpoilerText(
                    text = server.address.substringAfter("://"),
                    hiddenDescription = stringResource(R.string.common_server_address_hidden),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                )
            }
        }
        if (account != null) {
            add { shape ->
                InfoRow(stringResource(R.string.argocd_signed_in_with), AppIcons.Outlined.Link, shape) {
                    InfoValue(signInName(account.identityProvider, server).text())
                }
            }
            if (account.groups.isNotEmpty()) {
                add { shape ->
                    InfoRow(stringResource(R.string.argocd_groups), AppIcons.Outlined.Category, shape) {
                        InfoValue(account.groups.joinToString())
                    }
                }
            }
        }
        add { shape -> CertificateRow(server.trustedCertificate, shape) }
    }
    SegmentedListSection(title = null) {
        rows.forEachIndexed { index, row -> row(segmentedShape(index, rows.size)) }
    }
}

/** The fingerprint only matters when comparing it, so it stays folded away until then. */
@Composable
private fun CertificateRow(trustedCertificate: String?, shape: Shape) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    InfoRow(
        label = stringResource(R.string.argocd_certificate),
        icon = AppIcons.Outlined.Lock,
        shape = shape,
        onClick = trustedCertificate?.let { { isExpanded = !isExpanded } },
        onClickLabel = stringResource(
            if (isExpanded) R.string.argocd_hide_fingerprint else R.string.argocd_show_fingerprint,
        ),
        trailingIcon = when {
            trustedCertificate == null -> null
            isExpanded -> AppIcons.Outlined.ExpandLess
            else -> AppIcons.Outlined.ExpandMore
        },
    ) {
        InfoValue(
            stringResource(
                if (trustedCertificate == null) R.string.argocd_verified else R.string.argocd_trusted_by_you,
            ),
        )
        if (trustedCertificate != null && isExpanded) {
            Text(
                text = fingerprintLines(trustedCertificate),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    icon: ImageVector,
    shape: Shape,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    trailingIcon: ImageVector? = null,
    value: @Composable ColumnScope.() -> Unit,
) {
    Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick == null) {
                        Modifier
                    } else {
                        Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick)
                    },
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            IconTile(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                value()
            }
            trailingIcon?.let { Icon(it, contentDescription = null) }
        }
    }
}

@Composable
private fun InfoValue(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodyLarge)
}

/** Never names the server's own address, which the sheet hides: Argo CD's Dex is an issuer on it. */
internal fun signInName(identityProvider: String?, server: ArgoCdServer): UiText {
    val host = serverAddress(identityProvider ?: return uiText(R.string.argocd_local_account)).host
    return if (host == serverAddress(server.address).host) {
        uiText(R.string.argocd_single_sign_on)
    } else {
        uiText(host)
    }
}

internal fun withoutHost(message: String, server: ArgoCdServer): String =
    message.replace(serverAddress(server.address).host, "•••")

private const val FINGERPRINT_BYTES_PER_LINE = 8

/** Breaks the lines between bytes, so no byte is broken in two. */
internal fun fingerprintLines(fingerprint: String): String =
    fingerprint.split(':').chunked(FINGERPRINT_BYTES_PER_LINE).joinToString("\n") { it.joinToString(":") }

@Preview(showBackground = true)
@Composable
private fun ServerInfoContentPreview() {
    KubeNexusTheme {
        ServerInfoContent(
            session = ArgoCdSession(
                ArgoCdServer("https://argocd.example.com", List(32) { "AB" }.joinToString(":")),
                "admin@example.com",
                isSignedIn = true,
            ),
            info = DetailState(
                details = ArgoCdAccountInfo("v3.6.7", "https://id.example.com", listOf("admins")),
                isLoading = false,
            ),
            onSignOut = {},
        )
    }
}
