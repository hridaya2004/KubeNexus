package dev.hridaya.kubenexus.presentation.favorites

import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.Favorite

object ArgoCdFavorite : Favorite {
    override val key = "argocd"
    override val title = "Argo CD"
    override val description = uiText(R.string.common_watch_sync_and_roll_back)
}
