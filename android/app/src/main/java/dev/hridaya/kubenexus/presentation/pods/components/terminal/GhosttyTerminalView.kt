package dev.hridaya.kubenexus.presentation.pods.components.terminal

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.HandleBack
import dev.hridaya.kubenexus.presentation.common.share.AppClipboard
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiAction
import dev.hridaya.kubenexus.presentation.pods.detail.PodDetailUiState
import dev.hridaya.kubenexus.presentation.pods.detail.components.ContainerPicker

@Composable
fun GhosttyTerminalView(
    uiState: PodDetailUiState,
    engine: GhosttyTerminalEngine,
    onAction: (PodDetailUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val snapshot by engine.snapshot.collectAsState()
    val isImeVisible = WindowInsets.isImeVisible

    var terminalSelection by remember { mutableStateOf<TerminalSelection?>(null) }
    var modifiers by remember { mutableStateOf(TerminalModifiers()) }

    // When soft keyboard is visible and user presses back, forcefully clear focus and hide keyboard so layout expands to full screen
    HandleBack(enabled = isImeVisible) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    // Force layout expansion when IME visibility changes to hidden (e.g. system back key / IME close)
    LaunchedEffect(isImeVisible) {
        if (!isImeVisible) {
            focusManager.clearFocus(force = true)
        }
    }

    LaunchedEffect(Unit) {
        if (!engine.isNativeLoaded) {
            engine.initialize()
        }
    }

    LaunchedEffect(uiState.isTerminalActive) {
        if (!uiState.isTerminalActive) {
            terminalSelection = null
            focusManager.clearFocus(force = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .imePadding(),
    ) {
        val containers = (
            uiState.podDetails?.initContainers.orEmpty() +
                uiState.podDetails?.containers.orEmpty()
            ).distinctBy { it.name }
        if (containers.size > 1) {
            ContainerPicker(
                containers = containers,
                selected = uiState.selectedContainer,
                onSelect = { onAction(PodDetailUiAction.SelectContainer(it)) },
            )
        }

        val pasteClipboard = {
            val clipboard =
                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = clipboard.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val pasteText = clip.getItemAt(0).text?.toString().orEmpty()
                if (pasteText.isNotEmpty()) {
                    engine.sendPaste(pasteText)
                }
            }
        }

        val copyTerminal = {
            val snap = snapshot
            if (snap != null) {
                val selectionRange =
                    terminalSelection?.normalized(snap.cols * snap.rows)
                val copiedText = if (selectionRange != null) {
                    extractSelectionText(snap, selectionRange)
                } else {
                    extractSelectionText(
                        snap,
                        0 until (snap.cols * snap.rows),
                    )
                }
                if (!copiedText.isNullOrBlank()) {
                    AppClipboard.copy(
                        context,
                        resources.getString(R.string.pods_terminal_output),
                        copiedText,
                        sensitive = true,
                    )
                }
            }
        }

        // Pure pitch black terminal box
        Surface(
            color = GhosttyBg,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (uiState.isTerminalActive) Modifier.keepScreenOn() else Modifier)
                .border(1.dp, GhosttyBorder, MaterialTheme.shapes.large)
                .clip(MaterialTheme.shapes.large),
        ) {
            Column(modifier = Modifier.fillMaxSize()) terminal@{
                TerminalHeaderBar(uiState = uiState)

                // Render TerminalCanvas & selection controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(GhosttyBg),
                ) {
                    val showsPlaceholder = if (uiState.isTerminalActive) {
                        false
                    } else {
                        remember(snapshot) {
                            snapshot?.codepoints?.none { it != 0 && it != 32 } ?: true
                        }
                    }

                    if (uiState.isTerminalActive) {
                        TerminalKeyboardInput(
                            onInput = { keystrokes ->
                                if (modifiers.hasAny && keystrokes.length == 1 && keystrokes != "\u007F") {
                                    // A character typed with CTRL or ALT armed releases the modifiers.
                                    engine.sendText(modifiers.apply(keystrokes[0]))
                                    modifiers = TerminalModifiers()
                                } else {
                                    engine.sendText(keystrokes)
                                }
                            },
                            focusRequester = focusRequester,
                            modifier = Modifier
                                .size(1.dp)
                                .alpha(0f),
                        )
                    }

                    if (showsPlaceholder) {
                        TerminalDetachedPlaceholder(
                            isOnline = uiState.isOnline,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        TerminalCanvas(
                            snapshot = snapshot,
                            selection = terminalSelection,
                            onSelectionChange = { terminalSelection = it },
                            onResize = { cols, rows, cellW, cellH, _, _ ->
                                engine.resize(cols, rows, cellW, cellH)
                            },
                            onScroll = { delta, x, y ->
                                engine.scroll(delta, x, y)
                            },
                            onTap = {
                                if (terminalSelection != null) {
                                    terminalSelection = null
                                } else if (isImeVisible) {
                                    focusManager.clearFocus(force = true)
                                    keyboardController?.hide()
                                } else if (uiState.isTerminalActive) {
                                    focusRequester.requestFocus()
                                    keyboardController?.show()
                                }
                            },
                            // The grid ends above the toolbar, so it never hides the prompt.
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = if (isImeVisible) 0.dp else TOOLBAR_CLEARANCE),
                        )
                    }

                    this@terminal.AnimatedVisibility(
                        visible = !isImeVisible,
                        enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                            slideInVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it },
                        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                            slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                    ) {
                        TerminalToolbar(
                            isActive = uiState.isTerminalActive,
                            canAttach = uiState.isContainerAttachable,
                            onAttach = { onAction(PodDetailUiAction.StartInteractiveTerminal()) },
                            onDisconnect = { onAction(PodDetailUiAction.StopInteractiveTerminal) },
                            onShowKeyboard = {
                                focusRequester.requestFocus()
                                keyboardController?.show()
                            },
                            onCopy = copyTerminal,
                            onPaste = pasteClipboard,
                            onSelectAll = {
                                val snap = snapshot
                                if (snap != null && snap.cols > 0 && snap.rows > 0) {
                                    terminalSelection =
                                        TerminalSelection(0, (snap.cols * snap.rows) - 1)
                                }
                            },
                            onClear = {
                                onAction(PodDetailUiAction.ClearTerminal)
                                terminalSelection = null
                            },
                        )
                    }
                }
            }
        }

        // Accessory keys bar (Virtual keys for ESC, TAB, CTRL, ALT, UP, DOWN, etc.)
        Spacer(modifier = Modifier.height(6.dp))
        TerminalKeysBar(
            engine = engine,
            focusRequester = focusRequester,
            modifiers = modifiers,
            onModifiersChange = { modifiers = it },
            // The toolbar is hidden while the keyboard is up, and closing it would resize the grid
            // under the selection.
            onCopy = if (isImeVisible && terminalSelection != null) copyTerminal else null,
            onPaste = if (isImeVisible) pasteClipboard else null,
        )
    }
}

private val TOOLBAR_CLEARANCE = 80.dp
