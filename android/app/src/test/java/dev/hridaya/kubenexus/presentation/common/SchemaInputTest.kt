package dev.hridaya.kubenexus.presentation.common

import dev.hridaya.kubenexus.domain.explore.SchemaNode
import dev.hridaya.kubenexus.domain.explore.SchemaType
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SchemaInputTest {

    @Test
    fun `text that looks like a number stays text`() {
        assertEquals(JsonPrimitive("80"), SchemaType.TEXT.parse("80"))
    }

    @Test
    fun `a port or percentage is a number only when it reads as one`() {
        assertEquals(JsonPrimitive(80L), SchemaType.INTEGER_OR_TEXT.parse("80"))
        assertEquals(JsonPrimitive("25%"), SchemaType.INTEGER_OR_TEXT.parse("25%"))
    }

    @Test
    fun `a field the cluster does not type takes the chosen type`() {
        val untyped = SchemaNode(SchemaType.ANY, "Anything")
        val text = SchemaNode(SchemaType.TEXT, choices = listOf("a"))

        assertEquals(SchemaType.TEXT, null.asType(SchemaType.TEXT).type)
        assertEquals("Anything", untyped.asType(SchemaType.NUMBER).description)
        assertEquals(text, text.asType(SchemaType.TEXT))
    }

    @Test
    fun `a whole number takes no fraction`() {
        assertNull(SchemaType.INTEGER.parse("1.5"))
        assertEquals(JsonPrimitive(1.5), SchemaType.NUMBER.parse("1.5"))
        assertNull(SchemaType.NUMBER.parse("NaN"))
    }
}
