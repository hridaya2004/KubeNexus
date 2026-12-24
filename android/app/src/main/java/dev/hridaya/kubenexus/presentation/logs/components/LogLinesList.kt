package dev.hridaya.kubenexus.presentation.logs.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.presentation.common.UiText
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.logs.LogsUiState

@Composable
internal fun LogLinesList(
    rows: LogRows,
    wrapLines: Boolean,
    highlightQuery: String,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val horizontalScrollState = rememberScrollState()
    val lineModifier =
        if (wrapLines) {
            Modifier.fillMaxWidth()
        } else {
            Modifier.horizontalScroll(horizontalScrollState)
        }

    SelectionContainer(modifier = lineModifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = modifier.fillMaxSize(),
        ) {
            items(count = rows.lineCount, key = rows::numberAt, contentType = { "line" }) { position ->
                val line = rows.lineAt(position)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                ) {
                    Text(
                        text = rows.numberAt(position).toString().padStart(4, ' '),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = TerminalGutter,
                        modifier = Modifier.width(36.dp),
                    )

                    val parsedLine = remember(line, highlightQuery) {
                        parseAnsiToAnnotatedString(line, highlightQuery)
                    }

                    // Unwrapped lines sit in a horizontal scroll, where the row's width is
                    // unbounded: a weight there measures the text at zero width, so it only
                    // applies when wrapping, as in the Logcat list.
                    Text(
                        text = parsedLine,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                        ),
                        color = TerminalText,
                        softWrap = wrapLines,
                        modifier = if (wrapLines) Modifier.weight(1f) else Modifier,
                    )
                }
            }
            items(
                count = rows.notices.size,
                key = { "notice $it" },
                contentType = { "notice" },
            ) { position ->
                Text(
                    text = rows.notices[position].text(),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = TerminalYellow,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
    }
}

/** The rows on screen: the log lines, or only those at [matches] while searching, then the notices. */
internal class LogRows(private val state: LogsUiState, private val matches: List<Int>?) {
    val lineCount: Int get() = matches?.size ?: state.lines.size

    val notices: List<UiText> get() = state.notices

    val size: Int get() = lineCount + notices.size

    fun lineAt(position: Int): String = state.lines.getOrElse(indexAt(position)) { "" }

    fun numberAt(position: Int): Int = state.firstLineNumber + indexAt(position)

    private fun indexAt(position: Int): Int = matches?.getOrNull(position) ?: position
}
