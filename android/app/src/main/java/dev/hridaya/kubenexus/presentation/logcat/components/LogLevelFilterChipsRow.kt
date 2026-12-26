package dev.hridaya.kubenexus.presentation.logcat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.logcat.LogLevel
import dev.hridaya.kubenexus.presentation.common.components.ChoiceToggleButton
import dev.hridaya.kubenexus.ui.theme.logColors

@Composable
fun LogLevelFilterChipsRow(
    selectedLogLevel: LogLevel?,
    logCount: Int,
    levelCounts: Map<LogLevel, Int>,
    onSelectLogLevel: (LogLevel?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChoiceToggleButton(
            selected = selectedLogLevel == null,
            onClick = {
                onSelectLogLevel(null)
            },
            label = {
                Text(
                    stringResource(R.string.logcat_all_with_count, logCount),
                    style = (
                        if (selectedLogLevel == null) {
                            MaterialTheme.typography.labelMediumEmphasized
                        } else {
                            MaterialTheme.typography.labelMedium
                        }
                        ).copy(fontFamily = FontFamily.Monospace),
                )
            },
        )

        val logLevels = listOf(
            LogLevel.VERBOSE,
            LogLevel.DEBUG,
            LogLevel.INFO,
            LogLevel.WARN,
            LogLevel.ERROR,
            LogLevel.FATAL,
        )

        logLevels.forEach { level ->
            val levelCount = levelCounts[level] ?: 0
            ChoiceToggleButton(
                selected = selectedLogLevel == level,
                onClick = {
                    onSelectLogLevel(if (selectedLogLevel == level) null else level)
                },
                label = {
                    Text(
                        "${level.code} ($levelCount)",
                        style = (
                            if (selectedLogLevel == level) {
                                MaterialTheme.typography.labelMediumEmphasized
                            } else {
                                MaterialTheme.typography.labelMedium
                            }
                            ).copy(fontFamily = FontFamily.Monospace),
                    )
                },
                icon = {
                    Box(
                        modifier = Modifier
                            .wrapContentSize()
                            .size(8.dp)
                            .background(logColors.forLevel(level), MaterialTheme.shapes.full),
                    )
                },
            )
        }
    }
}
