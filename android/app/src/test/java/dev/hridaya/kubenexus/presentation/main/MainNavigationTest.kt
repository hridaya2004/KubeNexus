package dev.hridaya.kubenexus.presentation.main

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavKey
import dev.hridaya.kubenexus.presentation.navigation.Destination
import dev.hridaya.kubenexus.presentation.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MainNavigationTest {

    private val pods = Screen.ResourceList("v1/pods")
    private val web = Screen.ResourceDetail("v1/pods", "default", "web")
    private val db = Screen.ResourceDetail("v1/pods", "default", "db")

    private fun navigationAt(vararg screens: Screen) = MainNavigation(
        backStack = mutableListOf<NavKey>(Screen.TopLevel, *screens),
        currentDestination = mutableStateOf(Destination.Settings),
        showPortForwards = mutableStateOf(true),
    )

    @Test
    fun `an item chosen from a list replaces the open one, so back leads to the list`() {
        val navigation = navigationAt(pods)

        navigation.openFromList(web)
        navigation.openFromList(db)
        assertEquals(listOf(Screen.TopLevel, pods, db), navigation.backStack)

        navigation.back()
        assertEquals(listOf(Screen.TopLevel, pods), navigation.backStack)
    }

    @Test
    fun `an Argo CD application chosen from the list replaces the open one`() {
        val web = Screen.ArgoApplication("argocd", "web")
        val navigation = navigationAt(Screen.ArgoApplications)

        navigation.openFromList(Screen.ArgoApplication("argocd", "api"))
        navigation.openFromList(web)

        assertEquals(listOf(Screen.TopLevel, Screen.ArgoApplications, web), navigation.backStack)
    }

    @Test
    fun `an item opened from another item stacks over it`() {
        val navigation = navigationAt(pods, web)

        navigation.open(db)

        assertEquals(listOf(Screen.TopLevel, pods, web, db), navigation.backStack)
    }

    @Test
    fun `back never leaves the tabs`() {
        val navigation = navigationAt()

        navigation.back()

        assertEquals(listOf<NavKey>(Screen.TopLevel), navigation.backStack)
    }

    @Test
    fun `another cluster closes only the screens of the last one`() {
        val navigation = navigationAt(Screen.ManageClusters, pods, web)

        navigation.closeClusterScreens()

        assertEquals(listOf(Screen.TopLevel, Screen.ManageClusters), navigation.backStack)
    }

    @Test
    fun `going home closes everything over the home tab`() {
        val navigation = navigationAt(pods, web)

        navigation.showHome()

        assertEquals(listOf<NavKey>(Screen.TopLevel), navigation.backStack)
        assertEquals(Destination.Home, navigation.currentDestination)
        assertFalse(navigation.showsPortForwards)
    }
}
