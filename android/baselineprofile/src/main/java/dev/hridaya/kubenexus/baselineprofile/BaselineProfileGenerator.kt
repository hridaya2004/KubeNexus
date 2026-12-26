package dev.hridaya.kubenexus.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.textAsString
import androidx.test.uiautomator.uiAutomator
import org.junit.Rule
import org.junit.Test

/** Covers what works without a cluster, since the emulator has none to connect to. */
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startup() = rule.collect(PACKAGE_NAME, includeInStartupProfile = true) { startApp() }

    @Test
    fun tabs() = rule.collect(PACKAGE_NAME) {
        startApp()
        uiAutomator {
            listOf("Resources", "Explore", "Settings").forEach { tab ->
                onElement { textAsString() == tab }.click()
                waitForStableInActiveWindow()
            }
        }
    }

    private fun MacrobenchmarkScope.startApp() {
        pressHome()
        startActivityAndWait()
    }

    private companion object {
        const val PACKAGE_NAME = "dev.hridaya.kubenexus"
    }
}
