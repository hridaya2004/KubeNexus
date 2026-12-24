package dev.hridaya.kubenexus.presentation.argocd.install

import com.google.android.play.core.splitinstall.model.SplitInstallSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ArgoCdInstallerTest {
    private fun of(status: Int, downloaded: Long = 0, total: Long = 0) =
        argoCdInstall(status, downloaded, total)

    @Test
    fun `a download reports how far it is`() {
        assertEquals(
            ArgoCdInstall.Downloading(0.25f),
            of(SplitInstallSessionStatus.DOWNLOADING, downloaded = 5, total = 20),
        )
    }

    @Test
    fun `a download of unknown size has not progressed`() {
        assertEquals(ArgoCdInstall.Downloading(0f), of(SplitInstallSessionStatus.DOWNLOADING))
    }

    @Test
    fun `a cancelled install can be started again`() {
        assertEquals(ArgoCdInstall.NotInstalled, of(SplitInstallSessionStatus.CANCELED))
    }
}
