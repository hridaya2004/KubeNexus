package dev.hridaya.kubenexus.presentation.argocd

import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationStatusTest {

    @Test
    fun `a repository is named by its owner and name, however it is addressed`() {
        assertEquals("argoproj/apps", shortRepoName("https://github.com/argoproj/apps.git"))
        assertEquals("argoproj/apps", shortRepoName("git@github.com:argoproj/apps.git"))
        assertEquals("argoproj/apps", shortRepoName("https://github.com/argoproj/apps/"))
    }

    @Test
    fun `only commits are shortened`() {
        assertEquals(
            "v1.22.0, 41847a3",
            shortRevisions(listOf("v1.22.0", "41847a3fefff0a8686b088cb749e45dbdaa53f5c")),
        )
    }
}
