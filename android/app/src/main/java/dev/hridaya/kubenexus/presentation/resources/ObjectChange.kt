package dev.hridaya.kubenexus.presentation.resources

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons

/** A change to an object that its page offers and asks to confirm. */
enum class ObjectChange(@param:StringRes val label: Int, val icon: ImageVector) {
    Scale(R.string.resources_scale, AppIcons.Outlined.Tune),
    Restart(R.string.resources_restart, AppIcons.Outlined.RestartAlt),
    Delete(R.string.common_delete, AppIcons.Outlined.DeleteOutline),
}
