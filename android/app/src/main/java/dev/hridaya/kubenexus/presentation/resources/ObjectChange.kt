package dev.hridaya.kubenexus.presentation.resources

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** A change to an object that its page offers. */
enum class ObjectChange(@param:StringRes val label: Int, val icon: ImageVector) {
    Scale(R.string.resources_scale, AppIcons.Outlined.Tune),
    Restart(R.string.resources_restart, AppIcons.Outlined.RestartAlt),
    RunNow(R.string.resources_run_now, AppIcons.Outlined.PlayArrow),
    Suspend(R.string.resources_suspend, AppIcons.Outlined.Pause),
    Resume(R.string.resources_resume, AppIcons.Outlined.Schedule),
    Cordon(R.string.resources_cordon, AppIcons.Outlined.Block),
    Uncordon(R.string.resources_uncordon, AppIcons.Outlined.CheckCircle),
    Delete(R.string.common_delete, AppIcons.Outlined.DeleteOutline),
    ;

    /** Undone by one tap on the same button, so not worth a question. */
    val needsNoQuestion: Boolean get() = this in setOf(Suspend, Resume, Cordon, Uncordon)
}
