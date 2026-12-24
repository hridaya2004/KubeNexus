package dev.hridaya.kubenexus.presentation.create.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.create.PodDraft

@Composable
internal fun PodFields(
    draft: PodDraft,
    errors: Map<String, String>,
    onChange: (PodDraft) -> Unit,
    namespacePicker: @Composable () -> Unit,
) {
    FormGroup {
        FormTextField(
            label = stringResource(R.string.common_name),
            value = draft.name,
            error = errors["name"],
            onValueChange = { onChange(draft.copy(name = it)) },
            placeholder = stringResource(R.string.create_my_pod),
        )
        namespacePicker()
        FormTextField(
            label = stringResource(R.string.create_image),
            value = draft.image,
            error = errors["image"],
            onValueChange = { onChange(draft.copy(image = it)) },
            placeholder = stringResource(R.string.create_nginx_1_27),
        )
        FormTextField(
            label = stringResource(R.string.create_container_port_optional),
            value = draft.containerPort,
            error = errors["containerPort"],
            onValueChange = { onChange(draft.copy(containerPort = it)) },
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Done,
        )
    }
}
