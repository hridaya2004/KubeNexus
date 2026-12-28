package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.DecayAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class CollapsingHeaderTest {

    private val bar = TopAppBarState(
        initialHeightOffsetLimit = -50f,
        initialHeightOffset = 0f,
        initialContentOffset = 0f,
    )
    private val header = CollapsingHeader(
        collapsedFraction = mutableFloatStateOf(0f),
        appBar = object : TopAppBarScrollBehavior {
            override val state = bar
            override val isPinned = false
            override val snapAnimationSpec: AnimationSpec<Float>? = null
            override val flingAnimationSpec: DecayAnimationSpec<Float>? = null
            override val nestedScrollConnection = object : NestedScrollConnection {}
        },
        settleSpec = snap(),
    ).apply { height = 150f }

    private fun scroll(y: Float) =
        header.nestedScrollConnection.onPreScroll(Offset(0f, y), NestedScrollSource.UserInput).y

    private fun pullAtTop(y: Float) =
        header.nestedScrollConnection.onPostScroll(Offset.Zero, Offset(0f, y), NestedScrollSource.UserInput).y

    @Test
    fun `the title goes first and the header follows it`() {
        assertEquals(-40f, scroll(-40f), TOLERANCE)
        assertEquals(-40f, bar.heightOffset, TOLERANCE)
        assertEquals(0f, header.collapsedFraction, TOLERANCE)

        assertEquals(-85f, scroll(-85f), TOLERANCE)
        assertEquals(-50f, bar.heightOffset, TOLERANCE)
        assertEquals(0.5f, header.collapsedFraction, TOLERANCE)
    }

    @Test
    fun `the list gets what is left`() {
        assertEquals(-200f, scroll(-300f), TOLERANCE)
        assertEquals(1f, header.collapsedFraction, TOLERANCE)
        assertEquals(0f, scroll(-30f), TOLERANCE)
    }

    @Test
    fun `both come back only from the top of the list`() {
        scroll(-300f)
        assertEquals(0f, scroll(40f), TOLERANCE)
        assertEquals(150f, pullAtTop(150f), TOLERANCE)
        assertEquals(0f, header.collapsedFraction, TOLERANCE)
        assertEquals(-50f, bar.heightOffset, TOLERANCE)
        assertEquals(50f, pullAtTop(90f), TOLERANCE)
        assertEquals(0f, bar.heightOffset, TOLERANCE)
    }

    @Test
    fun `a half hidden header settles to the nearest end`() = runTest(OneFrameClock) {
        scroll(-90f)
        header.nestedScrollConnection.onPostFling(Velocity.Zero, Velocity.Zero)
        assertEquals(0f, header.collapsedFraction, TOLERANCE)
        assertEquals(-50f, bar.heightOffset, TOLERANCE)

        scroll(-90f)
        header.nestedScrollConnection.onPostFling(Velocity.Zero, Velocity.Zero)
        assertEquals(1f, header.collapsedFraction, TOLERANCE)
    }

    private object OneFrameClock : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R = onFrame(0L)
    }

    private companion object {
        const val TOLERANCE = 0.01f
    }
}
