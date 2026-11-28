package fr.spotifeur.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.spotifeur.R
import fr.spotifeur.data.equalizer.EqualizerPreset
import fr.spotifeur.ui.glass.GlassBottomSheet
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassEmptyState
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.theme.GoogleSansRounded

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomPresetsSheet(
    presets: List<EqualizerPreset>,
    pinnedPresetsNames: List<String>,
    onPresetSelected: (EqualizerPreset) -> Unit,
    onPinToggled: (EqualizerPreset) -> Unit,
    onRename: (EqualizerPreset) -> Unit,
    onDelete: (EqualizerPreset) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    GlassBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        title = stringResource(R.string.equalizer_presets_saved_title),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            if (presets.isEmpty()) {
                GlassEmptyState(
                    title = stringResource(R.string.equalizer_presets_saved_title),
                    subtitle = stringResource(R.string.equalizer_presets_empty),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(presets, key = { it.name }) { preset ->
                        CustomPresetItem(
                            preset = preset,
                            isPinned = pinnedPresetsNames.contains(preset.name),
                            onClick = {
                                onPresetSelected(preset)
                                onDismiss()
                            },
                            onPinClick = { onPinToggled(preset) },
                            onRenameClick = { onRename(preset) },
                            onDeleteClick = { onDelete(preset) }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CustomPresetItem(
    preset: EqualizerPreset,
    isPinned: Boolean,
    onClick: () -> Unit,
    onPinClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    GlassCard(
        onClick = onClick,
        shape = GlassShapes.md,
        tier = GlassTier.Subtle,
        borderBrush = if (isPinned) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                GlassSurface(
                    shape = CircleShape,
                    tier = GlassTier.Accent,
                    borderBrush = GlassTokens.VioletBorderBrush,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = preset.displayName.firstOrNull()?.toString()?.uppercase() ?: "C",
                            style = MaterialTheme.typography.titleMedium,
                            color = GlassTokens.VioletHighlight,
                            fontFamily = GoogleSansRounded,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = GlassTokens.TextPrimary,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row {
                IconButton(onClick = onPinClick) {
                    Icon(
                        imageVector = if (isPinned) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = if (isPinned) stringResource(R.string.equalizer_presets_cd_unpin) else stringResource(R.string.equalizer_presets_cd_pin),
                        tint = if (isPinned) GlassTokens.VioletHighlight else GlassTokens.TextSecondary
                    )
                }
                IconButton(onClick = onRenameClick) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.equalizer_presets_cd_rename),
                        tint = GlassTokens.TextSecondary
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.equalizer_presets_cd_delete),
                        tint = GlassTokens.TextError
                    )
                }
            }
        }
    }
}
