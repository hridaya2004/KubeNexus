package dev.hridaya.kubenexus.data.portforward

import android.content.Context
import android.view.accessibility.AccessibilityManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** How long a stopped port-forward stays listed so the stop can be undone. */
internal fun interface UndoWindow {
    fun millis(): Long
}

/** Ten seconds, or longer when the user's accessibility settings ask for more time to act. */
internal class AndroidUndoWindow @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : UndoWindow {

    override fun millis(): Long =
        context.getSystemService(AccessibilityManager::class.java).getRecommendedTimeoutMillis(
            DEFAULT_MILLIS,
            AccessibilityManager.FLAG_CONTENT_TEXT or AccessibilityManager.FLAG_CONTENT_CONTROLS,
        ).toLong()

    private companion object {
        const val DEFAULT_MILLIS = 10_000
    }
}
