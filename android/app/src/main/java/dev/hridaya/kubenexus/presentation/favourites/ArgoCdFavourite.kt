package dev.hridaya.kubenexus.presentation.favourites

import dev.hridaya.kubenexus.presentation.resources.Favourite

object ArgoCdFavourite : Favourite {
    override val key = "argocd"
    override val title = "Argo CD"
    override val description = "Watch, sync and roll back applications"
}
