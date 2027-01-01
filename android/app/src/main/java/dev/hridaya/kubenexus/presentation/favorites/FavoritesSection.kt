package dev.hridaya.kubenexus.presentation.favorites

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.presentation.common.components.ResourceGroupHeader
import dev.hridaya.kubenexus.presentation.common.text
import dev.hridaya.kubenexus.presentation.resources.Favorite
import dev.hridaya.kubenexus.presentation.resources.ResourceCatalog
import dev.hridaya.kubenexus.presentation.resources.kinds.GenericPresentation
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

/** Home category of favorites. Shows nothing while [favorites] is null (not loaded yet). */
@Composable
fun FavoritesSection(
    favorites: List<Favorite>?,
    customResources: List<GenericPresentation>,
    lastRefreshedAt: Long?,
    onOpen: (Favorite) -> Unit,
    onAddFavorite: (Favorite) -> Unit,
    onRemoveFavorite: (Favorite) -> Unit,
    onMoveFavorite: (Favorite, toIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (favorites == null) return
    var showsEditSheet by rememberSaveable { mutableStateOf(false) }

    if (showsEditSheet) {
        EditFavoritesSheet(
            favorites = favorites,
            customResources = customResources,
            onAddFavorite = onAddFavorite,
            onRemoveFavorite = onRemoveFavorite,
            onDismiss = { showsEditSheet = false },
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ResourceGroupHeader(title = stringResource(R.string.favorites_favorite), lastRefreshedAt = lastRefreshedAt)
        if (favorites.isEmpty()) {
            EmptyFavoritesView(onAdd = { showsEditSheet = true })
        } else {
            FavoritesGrid(
                favorites = favorites,
                onOpen = onOpen,
                onRemoveFavorite = onRemoveFavorite,
                onMoveFavorite = onMoveFavorite,
                onEdit = { showsEditSheet = true },
            )
        }
    }
}

@Composable
private fun EmptyFavoritesView(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.full,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIcons.Outlined.StarBorder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.favorites_no_favorites_yet),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            Button(onClick = onAdd, shapes = ButtonDefaults.shapes()) {
                Icon(
                    imageVector = AppIcons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.common_add))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FavoritesSectionPreview() {
    KubeNexusTheme {
        FavoritesSection(
            favorites = ResourceCatalog.all,
            customResources = emptyList(),
            lastRefreshedAt = System.currentTimeMillis(),
            onOpen = {},
            onAddFavorite = {},
            onRemoveFavorite = {},
            onMoveFavorite = { _, _ -> },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FavoritesSectionEmptyPreview() {
    KubeNexusTheme {
        FavoritesSection(
            favorites = emptyList(),
            customResources = emptyList(),
            lastRefreshedAt = null,
            onOpen = {},
            onAddFavorite = {},
            onRemoveFavorite = {},
            onMoveFavorite = { _, _ -> },
        )
    }
}
