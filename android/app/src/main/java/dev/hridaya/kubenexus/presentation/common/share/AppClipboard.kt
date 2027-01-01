package dev.hridaya.kubenexus.presentation.common.share

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.os.TransactionTooLargeException

/**
 * Copies text to the system clipboard.
 *
 * Since Android 13 the system shows a preview of copied text. Logs, terminal output, error
 * traces and object metadata can contain credentials or personal data, so those copies are
 * flagged with [ClipDescription.EXTRA_IS_SENSITIVE], which hides the preview.
 */
object AppClipboard {

    /** Returns false if [text] is more than Android can hand to the clipboard, about 1 MB. */
    fun copy(context: Context, label: String, text: String, sensitive: Boolean): Boolean {
        val clip = ClipData.newPlainText(label, text)
        if (sensitive) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        val failure = runCatching {
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
        }.exceptionOrNull() ?: return true
        // ClipboardManager wraps the cause in a plain RuntimeException.
        if (failure.cause !is TransactionTooLargeException) throw failure
        return false
    }
}
