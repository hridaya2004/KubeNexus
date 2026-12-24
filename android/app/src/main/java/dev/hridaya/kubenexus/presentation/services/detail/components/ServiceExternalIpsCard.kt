package dev.hridaya.kubenexus.presentation.services.detail.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.SegmentedColumn
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection

@Composable
internal fun ServiceExternalIpsCard(externalIPs: List<String>, modifier: Modifier = Modifier) {
    SegmentedListSection(title = stringResource(R.string.services_external_ips), modifier = modifier) {
        SegmentedColumn(items = externalIPs) { externalIp ->
            Text(
                text = externalIp,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
