package fr.spotifeur.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.spotifeur.R
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassDialog
import fr.spotifeur.ui.glass.GlassTextField
import fr.spotifeur.ui.glass.GlassTokens

@Composable
fun SavePresetDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.equalizer_presets_save_custom_title),
        confirmButton = {
            GlassButton(
                onClick = {
                    if (name.isBlank()) {
                        isError = true
                    } else {
                        onSave(name)
                        onDismiss()
                    }
                }
            ) {
                Text(stringResource(R.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.common_cancel),
                    color = GlassTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.equalizer_presets_save_custom_body),
                style = MaterialTheme.typography.bodyMedium,
                color = GlassTokens.TextSecondary,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            GlassTextField(
                value = name,
                onValueChange = {
                    name = it
                    isError = false
                },
                label = stringResource(R.string.equalizer_preset_name_placeholder),
                singleLine = true,
                isError = isError,
                modifier = Modifier.fillMaxWidth()
            )
            if (isError) {
                Text(
                    text = stringResource(R.string.equalizer_error_name_empty),
                    color = GlassTokens.TextError,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
fun RenamePresetDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var isError by remember { mutableStateOf(false) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.equalizer_presets_rename_title),
        confirmButton = {
            GlassButton(
                onClick = {
                    if (name.isBlank()) {
                        isError = true
                    } else {
                        onRename(name.trim())
                        onDismiss()
                    }
                }
            ) {
                Text(stringResource(R.string.equalizer_action_rename))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    stringResource(R.string.common_cancel),
                    color = GlassTokens.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            GlassTextField(
                value = name,
                onValueChange = {
                    name = it
                    isError = false
                },
                label = stringResource(R.string.equalizer_preset_name_placeholder),
                singleLine = true,
                isError = isError,
                modifier = Modifier.fillMaxWidth()
            )
            if (isError) {
                Text(
                    text = stringResource(R.string.equalizer_error_name_empty),
                    color = GlassTokens.TextError,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}
