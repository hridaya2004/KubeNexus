package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import kotlinx.coroutines.launch

/**
 * A modal sheet that floats above the bottom edge with every corner rounded, always fully open. For
 * short content: one that fills the screen or takes typing is better off attached to the edges.
 *
 * The Material sheet is only the transparent carrier of the visible one. Padding it instead would
 * leave a strip of it on screen when it hides, as it moves down by no more than the padded height.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetachedBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    ),
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = contentColorFor(BottomSheetDefaults.ContainerColor),
        scrimColor = scrimColor,
        dragHandle = null,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = BottomSheetDefaults.ContainerColor,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        ) {
            Column {
                BottomSheetDefaults.DragHandle(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clickable(onClickLabel = stringResource(R.string.common_close), role = Role.Button) {
                            scope.launch { sheetState.hide() }
                                .invokeOnCompletion { if (!sheetState.isVisible) onDismissRequest() }
                        },
                )
                content()
            }
        }
    }
}
