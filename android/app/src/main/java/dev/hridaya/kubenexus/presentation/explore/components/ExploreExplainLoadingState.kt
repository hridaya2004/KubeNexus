package dev.hridaya.kubenexus.presentation.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.LoadingContent

@Composable
fun ExploreExplainLoadingState(
    resourceKind: String,
    modifier: Modifier = Modifier,
) {
    LoadingContent(modifier = modifier, message = stringResource(R.string.explore_loading_named, resourceKind))
}
