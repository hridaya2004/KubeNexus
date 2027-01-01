package dev.hridaya.kubenexus.presentation.common

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalResources

/** Text for the user from code without resources at hand, such as a view model. */
@Immutable
sealed interface UiText {
    fun resolve(resources: Resources): String

    /** Text that is not the app's own, such as what a server answered. */
    data class Plain(val value: String) : UiText {
        override fun resolve(resources: Resources): String = value
    }

    data class Resource(@param:StringRes val id: Int, val args: List<Any>) : UiText {
        override fun resolve(resources: Resources): String =
            resources.getString(id, *Array(args.size) { args[it] })
    }

    data class Plural(@param:PluralsRes val id: Int, val quantity: Int, val args: List<Any>) : UiText {
        override fun resolve(resources: Resources): String =
            resources.getQuantityString(id, quantity, *Array(args.size) { args[it] })
    }
}

fun uiText(value: String): UiText = UiText.Plain(value)

fun uiText(@StringRes id: Int, vararg args: Any): UiText = UiText.Resource(id, args.toList())

fun uiPlural(@PluralsRes id: Int, quantity: Int, vararg args: Any): UiText =
    UiText.Plural(id, quantity, args.toList())

@Composable
fun UiText.text(): String = resolve(LocalResources.current)
