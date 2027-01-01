package dev.hridaya.kubenexus.presentation.testing

import android.content.ContextWrapper
import android.content.res.Resources
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.UiText
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.NodeList

/** What the app shows in English, read from strings.xml because unit tests have no resources. */
val UiText.english: String
    get() = when (this) {
        is UiText.Plain -> value
        is UiText.Resource -> english(id).format(Locale.ENGLISH, *args.toTypedArray())
        is UiText.Plural -> english(id, quantity).format(Locale.ENGLISH, *args.toTypedArray())
    }

fun english(id: Int): String = checkNotNull(strings[names[id]]) { "No string for $id" }

private fun english(id: Int, quantity: Int): String {
    val name = R.plurals::class.java.fields.first { it.getInt(null) == id }.name
    return plurals.getValue(name).getValue(if (quantity == 1) "one" else "other")
}

private val names: Map<Int, String> =
    R.string::class.java.fields.associate { it.getInt(null) to it.name }

private val document by lazy {
    DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/values/strings.xml"))
}

private val strings: Map<String, String> by lazy {
    document.getElementsByTagName("string").elements().associate { it.getAttribute("name") to it.text }
}

private val plurals: Map<String, Map<String, String>> by lazy {
    document.getElementsByTagName("plurals").elements().associate { plural ->
        plural.getAttribute("name") to
            plural.getElementsByTagName("item").elements().associate { it.getAttribute("quantity") to it.text }
    }
}

private fun NodeList.elements(): List<Element> = (0 until length).map { item(it) as Element }

private val Element.text: String
    get() = textContent.replace("\\", "")

object EnglishContext : ContextWrapper(null) {
    override fun getResources(): Resources = object : Resources(null, null, null) {
        override fun getString(id: Int, vararg formatArgs: Any?): String =
            english(id).format(Locale.ENGLISH, *formatArgs)
    }
}
