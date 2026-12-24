package dev.hridaya.kubenexus.presentation.create.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import dev.hridaya.kubenexus.domain.create.DeploymentDraft
import dev.hridaya.kubenexus.presentation.common.components.ReplicaStepper
import dev.hridaya.kubenexus.presentation.common.components.SectionTitle
import dev.hridaya.kubenexus.presentation.common.components.SingleChoiceButtonGroup

@Composable
internal fun DeploymentFields(
    draft: DeploymentDraft,
    errors: Map<String, String>,
    onChange: (DeploymentDraft) -> Unit,
    namespacePicker: @Composable () -> Unit,
) {
    FormGroup {
        FormTextField(
            label = "Name",
            value = draft.name,
            error = errors["name"],
            onValueChange = { onChange(draft.copy(name = it)) },
            placeholder = "my-web-app",
        )
        namespacePicker()
        FormTextField(
            label = "Image",
            value = draft.image,
            error = errors["image"],
            onValueChange = { onChange(draft.copy(image = it)) },
            placeholder = "nginx:1.27",
        )
    }

    FormGroup {
        val replicasError = errors["replicas"]
        FlowRow(
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = "Replicas", style = MaterialTheme.typography.titleMedium)
            ReplicaStepper(
                value = draft.replicas,
                onValueChange = { onChange(draft.copy(replicas = it)) },
                range = DeploymentDraft.REPLICAS,
            )
        }
        replicasError?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        FormTextField(
            label = "Container port",
            value = draft.containerPort,
            error = errors["containerPort"],
            onValueChange = { onChange(draft.copy(containerPort = it)) },
            keyboardType = KeyboardType.Number,
            imeAction = if (draft.hasService) ImeAction.Next else ImeAction.Done,
        )
    }

    SectionTitle(text = "Expose with Service")
    SingleChoiceButtonGroup(
        options = DeploymentDraft.SERVICE_TYPES,
        selected = draft.serviceType,
        label = { it },
        onSelect = { onChange(draft.copy(serviceType = it)) },
        buttonSize = ToggleButtonSize.Medium,
    )

    if (draft.hasService) {
        FormGroup {
            FormTextField(
                label = "Service port",
                value = draft.servicePort,
                error = errors["servicePort"],
                onValueChange = { onChange(draft.copy(servicePort = it)) },
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            )
        }
    }
}
