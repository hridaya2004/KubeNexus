package dev.hridaya.kubenexus.presentation.favourites

import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.uiText
import dev.hridaya.kubenexus.presentation.resources.Favourite

object ArgoCdFavourite : Favourite {
    override val key = "argocd"
    override val title = "Argo CD"
    override val description = uiText(R.string.common_watch_sync_and_roll_back)
}
