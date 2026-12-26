package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R

/** Labels and annotations as key/value rows with collapsible JSON. */
@Composable
internal fun ObjectMetadataCard(
    labels: Map<String, String>,
    annotations: Map<String, String>,
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier) {
        SectionTitle(text = stringResource(R.string.common_labels))
        if (labels.isEmpty()) NoneText() else MetadataEntriesCard(labels)
        SectionTitle(text = stringResource(R.string.common_annotations))
        if (annotations.isEmpty()) NoneText() else MetadataEntriesCard(annotations)
    }
}

@Composable
private fun NoneText() {
    Text(
        text = stringResource(R.string.common_none),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

private const val MAX_VISIBLE_ENTRIES = 4

/** Shows the first [MAX_VISIBLE_ENTRIES], so a long set cannot push the rest of the page away. */
@Composable
internal fun MetadataEntriesCard(entries: Map<String, String>, modifier: Modifier = Modifier) {
    var showsAll by rememberSaveable { mutableStateOf(false) }
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            val rows = entries.entries
            (if (showsAll) rows else rows.take(MAX_VISIBLE_ENTRIES)).forEach { (key, value) ->
                MetadataKeyValueRow(key = key, value = value)
            }
            if (rows.size > MAX_VISIBLE_ENTRIES) {
                TextButton(onClick = { showsAll = !showsAll }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(if (showsAll) R.string.common_show_less else R.string.common_show_all))
                }
            }
        }
    }
}
