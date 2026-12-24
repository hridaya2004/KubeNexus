package dev.hridaya.kubenexus.presentation.argocd.applications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.domain.argocd.ArgoCdAccountInfo
import dev.hridaya.kubenexus.domain.argocd.ArgoCdSession
import dev.hridaya.kubenexus.presentation.common.components.AppLoadingIndicator
import dev.hridaya.kubenexus.presentation.common.components.Fact
import dev.hridaya.kubenexus.presentation.common.components.FactGrid
import dev.hridaya.kubenexus.presentation.common.components.LargeActionButton
import dev.hridaya.kubenexus.presentation.resources.detail.DetailState
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** Who is signed in to which server, and the way out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ServerInfoSheet(
    session: ArgoCdSession,
    info: DetailState<ArgoCdAccountInfo>,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text(
                text = session.username,
                style = MaterialTheme.typography.titleLargeEmphasized,
                modifier = Modifier.semantics { heading() },
            )
            SelectionContainer {
                FactGrid(facts = factsOf(session, info.details), minColumnWidth = 240.dp)
            }
            if (info.isLoading) {
                AppLoadingIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            info.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            LargeActionButton(
                text = "Sign out",
                onClick = onSignOut,
                icon = AppIcons.Outlined.PowerSettingsNew,
                colors = ButtonDefaults.filledTonalButtonColors(),
            )
        }
    }
}

private fun factsOf(session: ArgoCdSession, info: ArgoCdAccountInfo?): List<Fact> = buildList {
    add(Fact("Server", session.server.address, monospace = true))
    if (info != null) {
        add(Fact("Argo CD version", info.serverVersion, monospace = true))
        add(Fact("Signed in with", info.identityProvider ?: "Local account"))
        if (info.groups.isNotEmpty()) add(Fact("Groups", info.groups.joinToString()))
    }
    val trusted = session.server.trustedCertificate
    if (trusted == null) {
        add(Fact("Certificate", "Verified"))
    } else {
        add(Fact("Certificate you trusted", trusted, monospace = true))
    }
}
