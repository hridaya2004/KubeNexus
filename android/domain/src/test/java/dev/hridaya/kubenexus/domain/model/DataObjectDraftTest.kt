package dev.hridaya.kubenexus.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DataObjectDraftTest {

    private fun draft(vararg entries: Pair<String, String>, name: String = "app-config") =
        DataObjectDraft(
            namespace = "default",
            name = name,
            entries = entries.map { DataEntryDraft(it.first, it.second) },
        )

    @Test
    fun `a complete draft is valid`() {
        assertTrue(draft("level" to "debug", "app.properties" to "a=b").validate().isEmpty())
    }

    @Test
    fun `a draft with no entries is valid`() {
        assertTrue(draft().validate().isEmpty())
    }

    @Test
    fun `names may contain dots but not uppercase`() {
        assertTrue(draft(name = "my.config-1").validate().isEmpty())
        assertEquals("name", draft(name = "MyConfig").validate().keys.single())
        assertEquals("name", draft(name = "").validate().keys.single())
        assertEquals("name", draft(name = "a".repeat(254)).validate().keys.single())
    }

    @Test
    fun `a namespace is required and must be a label`() {
        assertEquals("namespace", draft().copy(namespace = "").validate().keys.single())
        assertEquals("namespace", draft().copy(namespace = "A_b").validate().keys.single())
    }

    @Test
    fun `keys are checked per row`() {
        val errors =
            draft("ok" to "1", "" to "2", "bad key" to "3", ".." to "4", "ok" to "5").validate()

        assertEquals(setOf("entry:1", "entry:2", "entry:3", "entry:4"), errors.keys)
        assertEquals("Duplicate key", errors["entry:4"])
    }

    @Test
    fun `a key that holds binary data is reserved`() {
        val errors = draft("cert" to "x").validate(reservedKeys = setOf("cert"))

        assertEquals("entry:0", errors.keys.single())
    }

    @Test
    fun `the data may not exceed one mebibyte`() {
        val big = "x".repeat(DataObjectDraft.MAX_TOTAL_BYTES)

        assertEquals("entries", draft("k" to big).validate().keys.single())
    }
}
