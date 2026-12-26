package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ExplainDescriptionText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    if (text.isEmpty()) return

    val formattedText = remember(text) {
        val regex = Regex("""(?<!\n)(\s*)(More info\s*:\s*https?://\S+)""", RegexOption.IGNORE_CASE)
        text.replace(regex) { matchResult ->
            "\n\n${matchResult.groupValues[2]}"
        }.trim()
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val urlRegex = remember {
        Regex(
            """(More info\s*:\s*)?(https?://[^\s)\]>,"']+)""",
            RegexOption.IGNORE_CASE,
        )
    }

    val moreInfo = stringResource(R.string.explore_more_info)
    val annotatedString = remember(formattedText, primaryColor, moreInfo) {
        buildAnnotatedString {
            var currentIndex = 0
            val matches = urlRegex.findAll(formattedText)

            for (match in matches) {
                if (match.range.first > currentIndex) {
                    append(formattedText.substring(currentIndex, match.range.first))
                }
                val url = match.groupValues[2]
                withLink(
                    LinkAnnotation.Url(
                        url = url,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = primaryColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                    ),
                ) {
                    // The address itself is long and says little.
                    append(if (match.groupValues[1].isEmpty()) url else moreInfo)
                }
                currentIndex = match.range.last + 1
            }

            if (currentIndex < formattedText.length) {
                append(formattedText.substring(currentIndex))
            }
        }
    }

    Text(
        text = annotatedString,
        style = style,
        color = color,
        modifier = modifier,
    )
}

@Preview(showBackground = true)
@Composable
private fun ExplainDescriptionTextPreview() {
    KubeNexusTheme {
        ExplainDescriptionText(
            text = "Pod is a collection of containers that can run on a host. " +
                "More info: https://kubernetes.io/docs/concepts/workloads/pods/pod-overview/",
        )
    }
}
