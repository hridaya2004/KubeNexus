package dev.hridaya.kubenexus.presentation.navigation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.ui.icons.AppIcons

enum class Destination(
    @param:StringRes val title: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int? = null,
) {
    Home(
        title = R.string.common_home,
        selectedIcon = AppIcons.Filled.Home,
        unselectedIcon = AppIcons.Outlined.Home,
    ),
    Resources(
        title = R.string.common_resources,
        selectedIcon = AppIcons.Filled.Category,
        unselectedIcon = AppIcons.Outlined.Category,
    ),
    Explore(
        title = R.string.common_explore,
        selectedIcon = AppIcons.Filled.Explore,
        unselectedIcon = AppIcons.Outlined.Explore,
    ),
    Settings(
        title = R.string.common_settings,
        selectedIcon = AppIcons.Filled.Settings,
        unselectedIcon = AppIcons.Outlined.Settings,
    ),
    ;

    companion object {
        val topLevelDestinations: List<Destination>
            get() = entries
    }
}
