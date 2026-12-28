package dev.hridaya.kubenexus.presentation.common.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.toSize
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/**
 * The search and filters above a list. They and the large title of [appBar] scroll as one sheet
 * under the small app bar: first the title, then the header, then the list. Give the page
 * [nestedScrollConnection] in place of the one of [appBar].
 */
@Stable
internal class CollapsingHeader(
    collapsedFraction: MutableFloatState,
    private val appBar: TopAppBarScrollBehavior,
    private val settleSpec: AnimationSpec<Float>,
) {
    /** 0 while the header is all there, 1 once it is all under the app bar. */
    var collapsedFraction by collapsedFraction
        private set

    val isCollapsed by derivedStateOf { this.collapsedFraction > 0.5f }

    /** The height the header has when it is all there, in pixels. */
    var height by mutableFloatStateOf(0f)

    /** Where the middle of each icon is in the header when it is all there, and in the app bar. */
    internal val iconOrigins = mutableStateMapOf<HeaderIcon, Offset>()
    internal val iconSlots = mutableStateMapOf<HeaderIcon, Offset>()
    internal var part: LayoutCoordinates? = null
    internal val actionWidths = mutableStateMapOf<HeaderIcon?, Int>()

    val searchFocus = FocusRequester()

    var isSearchFocused = false

    /** Whatever is moving the header by itself, which a touch on the list ends. */
    private var settling: Job? = null

    /** The list may still be flinging when the search is opened, which must not hide it again. */
    private var shouldIgnoreFling = false

    private val titleHeight get() = -appBar.state.heightOffsetLimit

    /** How far the sheet has gone under the app bar, in pixels. */
    private var scrolled: Float
        get() = -appBar.state.heightOffset + collapsedFraction * height
        set(value) {
            appBar.state.heightOffset = -value.coerceIn(0f, titleHeight)
            if (height > 0f) collapsedFraction = ((value - titleHeight) / height).coerceIn(0f, 1f)
        }

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput) {
                shouldIgnoreFling = false
                settling?.cancel()
            }
            return if (available.y < 0f && !shouldIgnoreFling) scrollBy(available.y) else Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            appBar.state.contentOffset += consumed.y
            if (available.y <= 0f || shouldIgnoreFling) return Offset.Zero
            appBar.state.contentOffset = 0f
            return scrollBy(available.y)
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (!shouldIgnoreFling) coroutineScope { settling = launch { settle(available.y) } }
            return Velocity.Zero
        }
    }

    private fun scrollBy(y: Float): Offset {
        val before = scrolled
        scrolled = (before - y).coerceIn(0f, titleHeight + height)
        return Offset(0f, before - scrolled)
    }

    /** Leaves neither the title nor the header half under the app bar. */
    private suspend fun settle(velocity: Float) {
        val from = scrolled
        val stops = listOf(0f, titleHeight, titleHeight + height)
        stops.firstOrNull { abs(it - from) < 1f }?.let {
            scrolled = it
            return
        }
        val shown = stops.last { it < from }
        val hidden = stops.first { it > from }
        val target = when {
            velocity > 0f -> shown
            velocity < 0f -> hidden
            from - shown < hidden - from -> shown
            else -> hidden
        }
        // Stays between the two, or the spring would nudge the other part.
        animate(from, target, animationSpec = settleSpec) { value, _ -> scrolled = value.coerceIn(shown, hidden) }
    }

    /** Brings the header back with the keyboard up, wherever the list is. */
    suspend fun openSearch() {
        shouldIgnoreFling = true
        settling?.cancel()
        settling = currentCoroutineContext().job
        animate(collapsedFraction, 0f, animationSpec = settleSpec) { value, _ ->
            collapsedFraction = value.coerceIn(0f, 1f)
        }
        searchFocus.requestFocus()
    }
}

/** An icon that both the header and the app bar have, and that travels between the two. */
internal enum class HeaderIcon { Search, Namespaces }

@Composable
internal fun rememberCollapsingHeader(appBar: TopAppBarScrollBehavior): CollapsingHeader {
    val fraction = rememberSaveable { mutableFloatStateOf(0f) }
    val settleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val header = remember(fraction, appBar.state) { CollapsingHeader(fraction, appBar, settleSpec) }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(header) {
        // A hidden search box must not keep the keyboard.
        snapshotFlow { header.isCollapsed }.collect { isHidden ->
            if (isHidden && header.isSearchFocused) focusManager.clearFocus()
        }
    }
    return header
}

/** The part of the page that slides under the app bar with [header]. */
@Composable
internal fun HeaderPart(header: CollapsingHeader, content: @Composable () -> Unit) {
    Box(
        Modifier
            .onPlaced { header.part = it }
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                header.height = placeable.height.toFloat()
                val height = (placeable.height * (1f - header.collapsedFraction)).roundToInt()
                layout(placeable.width, height) {
                    // Not placed once it is gone, so that neither focus nor TalkBack finds it.
                    if (height > 0) placeable.place(0, height - placeable.height)
                }
            },
    ) {
        content()
    }
}

/** How far the search row has gone under the app bar, from 0 to 1. */
private fun Density.searchRowGone(header: CollapsingHeader): Float =
    (header.collapsedFraction * header.height / SearchBarDefaults.InputFieldHeight.toPx()).coerceAtMost(1f)

/**
 * How much of the search row is left to see, from 1 to 0. None halfway, where its icons have come
 * across and enter the app bar.
 */
private fun Density.searchRowLeft(header: CollapsingHeader): Float =
    (1f - 2f * searchRowGone(header)).coerceAtLeast(0f)

/** Fades the search row, which its icons leave behind. */
internal fun Modifier.fadingWith(header: CollapsingHeader): Modifier =
    graphicsLayer { alpha = searchRowLeft(header) }

/** The width of the [HeaderAction]s that the title need not leave free yet. */
internal fun Density.freeActionsWidth(header: CollapsingHeader): Float =
    if (header.collapsedFraction > 0f) header.actionWidths.values.sum() * searchRowLeft(header) else 0f

/** Marks the [icon] of the header that the [HeaderAction] of the same name carries off. */
internal fun Modifier.headerIcon(header: CollapsingHeader, icon: HeaderIcon): Modifier = this
    .onGloballyPositioned { coordinates ->
        val part = header.part?.takeIf { it.isAttached } ?: return@onGloballyPositioned
        val gone = Offset(0f, header.collapsedFraction * header.height)
        header.iconOrigins[icon] =
            part.positionInRoot() + part.localPositionOf(coordinates, coordinates.size.toSize().center) + gone
    }
    .graphicsLayer { alpha = if (header.collapsedFraction > 0f && icon in header.iconSlots) 0f else 1f }

/**
 * An app bar action that takes over from the search row of the [HeaderPart] as it slides away. It
 * brings its [icon] up from there, or fades in without one.
 */
@Composable
internal fun HeaderAction(
    header: CollapsingHeader,
    icon: HeaderIcon? = null,
    content: @Composable () -> Unit,
) {
    val isShown by remember(header) { derivedStateOf { header.collapsedFraction > 0f } }
    if (!isShown) return
    Box(
        Modifier
            .onSizeChanged { header.actionWidths[icon] = it.width }
            .onGloballyPositioned { coordinates ->
                if (icon != null) {
                    header.iconSlots[icon] = coordinates.positionInRoot() + coordinates.size.toSize().center
                }
            }
            .graphicsLayer {
                val gone = searchRowGone(header)
                val origin = header.iconOrigins[icon]
                val slot = header.iconSlots[icon]
                if (origin == null || slot == null) {
                    alpha = gone
                } else {
                    // Across before up, to come in beside a long title and not over it.
                    val across = LinearOutSlowInEasing.transform(1f - searchRowLeft(header))
                    translationX = (origin.x - slot.x) * (1f - across)
                    translationY = (origin.y - slot.y) * (1f - gone)
                }
            },
    ) {
        content()
    }
}

/** The app bar button that takes over from the search box of [header]. */
@Composable
internal fun HeaderSearchAction(header: CollapsingHeader, query: String) {
    val scope = rememberCoroutineScope()
    HeaderAction(header, HeaderIcon.Search) {
        SearchButton(onClick = { scope.launch { header.openSearch() } }, query = query)
    }
}

/** The search box of a [HeaderPart]. */
@Composable
internal fun HeaderSearchField(
    header: CollapsingHeader,
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    SearchField(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = placeholder,
        iconModifier = Modifier.headerIcon(header, HeaderIcon.Search),
        modifier = modifier
            .onFocusChanged { header.isSearchFocused = it.hasFocus }
            .focusRequester(header.searchFocus),
    )
}

/** An app bar action that comes and goes by itself, such as when its row has scrolled away. */
@Composable
internal fun AppBarAction(visible: Boolean, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec()),
        exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.defaultSpatialSpec()),
    ) {
        content()
    }
}

/** Opens a search from the app bar. A dot marks a [query] that is limiting what the page shows. */
@Composable
internal fun SearchButton(
    onClick: () -> Unit,
    query: String = "",
    label: String = stringResource(R.string.common_search),
) {
    val described = if (query.isBlank()) label else stringResource(R.string.common_search_named, query)
    ButtonTooltip(described, isInAppBar = true) {
        IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
            BadgedBox(badge = { if (query.isNotBlank()) Badge() }) {
                Icon(imageVector = AppIcons.Outlined.Search, contentDescription = described)
            }
        }
    }
}
