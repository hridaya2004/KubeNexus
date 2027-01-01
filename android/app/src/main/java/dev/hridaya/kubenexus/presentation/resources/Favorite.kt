package dev.hridaya.kubenexus.presentation.resources

import dev.hridaya.kubenexus.presentation.common.UiText

/** Something Home can keep a tile for: a resource kind or an integration. */
interface Favorite {
    /** The key the favorite is stored under. */
    val key: String
    val title: String
    val description: UiText
}
