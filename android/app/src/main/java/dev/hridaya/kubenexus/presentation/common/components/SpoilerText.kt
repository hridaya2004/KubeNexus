package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private const val SPECK_COUNT = 260

private class Speck(random: Random) {
    val x = random.nextFloat()
    val y = random.nextFloat()
    val drift = random.nextFloat() * 2f - 1f
    val phase = random.nextFloat()

    // A whole number of lives per loop, so the loop has no visible seam.
    val lives = random.nextInt(2, 5)
}

/** One line hidden under drifting specks until tapped; another tap hides it again. */
@Composable
fun SpoilerText(
    text: String,
    hiddenDescription: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    var isRevealed by remember(text) { mutableStateOf(false) }
    val reveal by animateFloatAsState(
        targetValue = if (isRevealed) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "spoiler_reveal",
    )
    val specks =
        remember { Random(text.hashCode()).let { random -> List(SPECK_COUNT) { Speck(random) } } }
    val time = if (isRevealed) {
        null
    } else {
        rememberInfiniteTransition(label = "spoiler").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 6000, easing = LinearEasing)),
            label = "spoiler_time",
        )
    }

    Box(
        modifier = modifier
            .clickable(onClickLabel = stringResource(if (isRevealed) R.string.common_hide else R.string.common_show)) {
                isRevealed = !isRevealed
            }
            .drawBehind {
                if (reveal >= 1f) return@drawBehind
                val now = time?.value ?: 0f
                specks.forEach { speck ->
                    val life = (now * speck.lives + speck.phase) % 1f
                    drawCircle(
                        color = color,
                        radius = 0.7.dp.toPx(),
                        center = Offset(
                            x = speck.x * size.width + speck.drift * life * 6.dp.toPx(),
                            y = speck.y * size.height,
                        ),
                        alpha = sin(life * PI.toFloat()) * (1f - reveal),
                    )
                }
            },
    ) {
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .graphicsLayer { alpha = reveal }
                .then(
                    if (isRevealed) {
                        Modifier
                    } else {
                        Modifier.clearAndSetSemantics { contentDescription = hiddenDescription }
                    },
                ),
        )
    }
}
