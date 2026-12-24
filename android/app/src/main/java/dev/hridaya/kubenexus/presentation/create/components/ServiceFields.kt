package dev.hridaya.kubenexus.presentation.create.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.hridaya.kubenexus.R
import dev.hridaya.kubenexus.domain.create.ServiceDraft
import dev.hridaya.kubenexus.presentation.common.components.SectionTitle
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup

@Composable
internal fun ServiceFields(
    draft: ServiceDraft,
    errors: Map<String, String>,
    onChange: (ServiceDraft) -> Unit,
    namespacePicker: @Composable () -> Unit,
) {
    FormGroup {
        FormTextField(
            label = stringResource(R.string.common_name),
            value = draft.name,
            error = errors["name"],
            onValueChange = { onChange(draft.copy(name = it)) },
            placeholder = stringResource(R.string.create_my_service),
        )
        namespacePicker()
        FormTextField(
            label = stringResource(R.string.create_selector_app_label),
            value = draft.selectorApp,
            error = errors["selectorApp"],
            onValueChange = { onChange(draft.copy(selectorApp = it)) },
            placeholder = stringResource(R.string.create_my_web_app),
        )
    }

    SectionTitle(text = stringResource(R.string.common_type))
    SingleChoiceButtonGroup(
        options = ServiceDraft.TYPES,
        selected = draft.serviceType,
        label = { it },
        onSelect = { onChange(draft.copy(serviceType = it)) },
        buttonSize = ToggleButtonSize.Medium,
    )

    FormGroup {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FormTextField(
                label = stringResource(R.string.common_port),
                value = draft.port,
                error = errors["port"],
                onValueChange = { onChange(draft.copy(port = it)) },
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
            FormTextField(
                label = stringResource(R.string.create_target_port),
                value = draft.targetPort,
                error = errors["targetPort"],
                onValueChange = { onChange(draft.copy(targetPort = it)) },
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
