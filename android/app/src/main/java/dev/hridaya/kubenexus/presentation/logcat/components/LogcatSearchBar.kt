package dev.hridaya.kubenexus.presentation.logcat.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.SearchField

@Composable
fun LogcatSearchBar(
    isExpanded: Boolean,
    searchQuery: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = isExpanded,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        modifier = modifier,
    ) {
        SearchField(
            query = searchQuery,
            onQueryChange = onQueryChange,
            placeholder = stringResource(R.string.common_filter_logs),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}
