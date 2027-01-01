package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import dev.hridaya.kubenexus.presentation.navigation.Destination
import dev.hridaya.kubenexus.presentation.navigation.Screen
import dev.hridaya.kubenexus.presentation.navigation.isClusterBound

/** Where the user is: the chosen tab, the screens opened over the tabs, and the port-forward sheet. */
@Stable
internal class MainNavigation(
    val backStack: MutableList<NavKey>,
    currentDestination: MutableState<Destination>,
    showPortForwards: MutableState<Boolean>,
) {
    var currentDestination by currentDestination
    var showsPortForwards by showPortForwards

    fun open(screen: Screen) {
        backStack.add(screen)
    }

    /**
     * Opens [screen] from a list. In the two-pane layout the list stays beside the opened item, so
     * choosing another row replaces the item instead of stacking a second one over it.
     */
    fun openFromList(screen: Screen) {
        val opened = backStack.lastOrNull()
        val shouldReplaceOpened = when (screen) {
            is Screen.ResourceDetail -> opened is Screen.ResourceDetail
            is Screen.ArgoApplication -> opened is Screen.ArgoApplication
            else -> false
        }
        if (shouldReplaceOpened) backStack.removeLastOrNull()
        backStack.add(screen)
    }

    fun back() {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }

    fun showTabs() {
        backStack.removeAll { it != Screen.TopLevel }
        showsPortForwards = false
    }

    fun showHome() {
        showTabs()
        currentDestination = Destination.Home
    }

    /** Closes every screen that shows data of the active cluster. */
    fun closeClusterScreens() {
        backStack.removeAll { (it as? Screen)?.isClusterBound == true }
    }
}

@Composable
internal fun rememberMainNavigation(): MainNavigation {
    val backStack = rememberNavBackStack(Screen.TopLevel)
    val currentDestination = rememberSaveable { mutableStateOf(Destination.Home) }
    val showPortForwards = rememberSaveable { mutableStateOf(false) }
    return remember(backStack) { MainNavigation(backStack, currentDestination, showPortForwards) }
}
