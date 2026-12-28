package dev.hridaya.kubenexus.presentation.explore.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.explore.ApiResource
import dev.hridaya.kubenexus.presentation.common.components.ScalingTopAppBar
import dev.hridaya.kubenexus.ui.icons.AppIcons
import dev.hridaya.kubenexus.ui.theme.KubeNexusTheme

@Composable
fun ExploreExplainTopBar(
    resource: ApiResource,
    onNavigateBack: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    ScalingTopAppBar(
        modifier = modifier,
        title = resource.kind,
        subtitle = {
            Text(
                text = resource.name,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .clickable(
                        onClickLabel = stringResource(R.string.explore_copy_kubectl_explain_command),
                        role = Role.Button,
                    ) {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val commandClip =
                            ClipData.newPlainText(
                                resources.getString(R.string.explore_command),
                                "kubectl explain ${resource.name}",
                            )
                        clipboard.setPrimaryClip(commandClip)
                    }
                    .padding(vertical = 4.dp),
            )
        },
        navigationIcon = {
            IconButton(onClick = onNavigateBack, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = AppIcons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                )
            }
        },
        actions = actions,
        scrollBehavior = scrollBehavior,
    )
}

@Preview(showBackground = true)
@Composable
private fun ExploreExplainTopBarPreview() {
    KubeNexusTheme {
        ExploreExplainTopBar(
            resource = ApiResource(
                name = "deployments",
                singularName = "deployment",
                isNamespaced = true,
                kind = "Deployment",
                verbs = listOf("get", "list", "watch", "create", "update", "patch", "delete"),
                group = "apps",
                version = "v1",
                shortNames = listOf("deploy"),
            ),
            onNavigateBack = {},
            scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(),
        )
    }
}
