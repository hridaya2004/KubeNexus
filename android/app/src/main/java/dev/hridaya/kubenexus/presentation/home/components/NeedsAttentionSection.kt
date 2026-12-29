package dev.hridaya.kubenexus.presentation.home.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.SegmentedListSection
import dev.hridaya.kubenexus.presentation.common.components.segmentedShape
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.resources.list.components.ResourceCard

private const val SHOWN_PODS = 3

/** The first few of [pods], and [onShowAll] when there are more. */
@Composable
fun NeedsAttentionSection(
    pods: List<ResourceRow>,
    onOpenPod: (ResourceRow) -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = pods.take(SHOWN_PODS)
    Column(modifier = modifier) {
        SegmentedListSection(title = stringResource(R.string.home_needs_attention)) {
            shown.forEachIndexed { index, pod ->
                ResourceCard(
                    row = pod,
                    showNamespace = true,
                    onClick = { onOpenPod(pod) },
                    shape = segmentedShape(index, shown.size),
                )
            }
        }
        if (pods.size > shown.size) {
            TextButton(onClick = onShowAll, shapes = ButtonDefaults.shapes()) {
                Text(text = pluralStringResource(R.plurals.home_show_all_pods, pods.size, pods.size))
            }
        }
    }
}
