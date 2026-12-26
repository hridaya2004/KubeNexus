package dev.hridaya.kubenexus.presentation.resources.list

import dev.hridaya.kubenexus.presentation.common.components.StatusTone
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.ResourceRow
import dev.hridaya.kubenexus.presentation.testing.EnglishContext
import org.junit.Assert.assertEquals
import org.junit.Test

class ResourceListOrderTest {

    private fun row(name: String, status: StatusTone, label: String, createdAt: Long) =
        ResourceRow(name, name, "shop", status, uiText(label), createdAtMillis = createdAt)

    private val rows = listOf(
        row("a", StatusTone.Healthy, "Running", createdAt = 3),
        row("b", StatusTone.Warning, "CrashLoopBackOff", createdAt = 1),
        row("c", StatusTone.Completed, "Completed", createdAt = 4),
        row("d", StatusTone.Failed, "Failed", createdAt = 2),
        row("e", StatusTone.Healthy, "Running", createdAt = 5),
    )
    private val resources = EnglishContext.resources

    private fun names(status: String? = null, sort: ResourceSort = ResourceSort.Name, query: String = "") =
        rows.arranged(query, status, sort, resources).joinToString("") { it.name }

    @Test
    fun `rows sort by name, age or how much they need attention`() {
        assertEquals("abcde", names())
        assertEquals("ecadb", names(sort = ResourceSort.Newest))
        assertEquals("dbaec", names(sort = ResourceSort.WorstStatus))
    }

    @Test
    fun `a status and a search both narrow the list`() {
        assertEquals("ae", names(status = "Running"))
        assertEquals("e", names(status = "Running", query = "e"))
        assertEquals("", names(status = "Failed", query = "e"))
    }

    @Test
    fun `statuses are counted worst first`() {
        assertEquals(
            listOf("Failed" to 1, "CrashLoopBackOff" to 1, "Running" to 2, "Completed" to 1),
            statusOptions(rows, selected = null, resources).map { it.label to it.count },
        )
    }

    @Test
    fun `a selected status stays once nothing has it any more`() {
        val options = statusOptions(rows.filter { it.name != "d" }, selected = "Failed", resources)

        assertEquals(StatusOption("Failed", tone = null, count = 0), options.last())
    }
}
