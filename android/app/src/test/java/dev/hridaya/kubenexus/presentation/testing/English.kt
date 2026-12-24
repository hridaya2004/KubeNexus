package dev.hridaya.kubenexus.presentation.testing

import android.content.ContextWrapper
import android.content.res.Resources
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.UiText
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** What the app shows in English, read from strings.xml because unit tests have no resources. */
val UiText.english: String
    get() = when (this) {
        is UiText.Plain -> value
        is UiText.Resource -> english(id).format(*args.toTypedArray())
    }

fun english(id: Int): String = checkNotNull(strings[names[id]]) { "No string for $id" }

private val names: Map<Int, String> =
    R.string::class.java.fields.associate { it.getInt(null) to it.name }

private val strings: Map<String, String> by lazy {
    val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/res/values/strings.xml"))
        .getElementsByTagName("string")
    (0 until nodes.length).map { nodes.item(it) as Element }
        .associate { it.getAttribute("name") to it.textContent.replace("\\", "") }
}

object EnglishContext : ContextWrapper(null) {
    override fun getResources(): Resources = object : Resources(null, null, null) {
        override fun getString(id: Int, vararg formatArgs: Any?): String =
            english(id).format(*formatArgs)
    }
}
