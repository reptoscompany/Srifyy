package fr.spotifeur.presentation.screens

import fr.spotifeur.presentation.utils.LocalAppHapticsConfig
import fr.spotifeur.presentation.utils.performAppCompatHapticFeedback
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.HapticFeedbackConstantsCompat
import fr.spotifeur.R
import fr.spotifeur.ui.glass.GlassBottomSheet
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassOutlinedButton
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTonalButton
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion

@Composable
fun SettingsSection(title: String, icon: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            Text(
                text = title,
                style = GlassTypography.sectionTitle,
                color = GlassTokens.VioletHighlight,
                modifier = Modifier.semantics { heading() },
            )
        }
        content()
    }
}

@Composable
fun SettingsItem(
    title: String,
    subtitle: String,
    leadingIcon: @Composable () -> Unit,
    trailingIcon: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        shape = GlassShapes.md,
        tier = GlassTier.Subtle,
        borderBrush = GlassTokens.SubtleBorderBrush,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier.padding(end = 16.dp).size(24.dp),
                contentAlignment = Alignment.Center,
            ) { leadingIcon() }

            Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassTokens.TextPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GlassTokens.TextSecondary,
                )
            }

            Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                trailingIcon()
            }
        }
    }
}

@Composable
fun SwitchSettingItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    leadingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val view = LocalView.current
    val appHapticsConfig = LocalAppHapticsConfig.current
    val motion = LocalGlassMotion.current
    val colorSpec = motion.spec(GlassMotionSpecs.FastColor)
    val titleColor by animateColorAsState(
        targetValue = if (enabled) GlassTokens.TextPrimary else GlassTokens.TextMuted,
        animationSpec = colorSpec,
        label = "switchSettingTitleColor",
    )
    val subtitleColor by animateColorAsState(
        targetValue = if (enabled) GlassTokens.TextSecondary else GlassTokens.TextMuted,
        animationSpec = colorSpec,
        label = "switchSettingSubtitleColor",
    )

    GlassSurface(
        shape = GlassShapes.md,
        tier = if (checked) GlassTier.Standard else GlassTier.Subtle,
        borderBrush = if (checked) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
        animateFill = true,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { newValue ->
                    performAppCompatHapticFeedback(
                        view,
                        appHapticsConfig,
                        HapticFeedbackConstantsCompat.GESTURE_START,
                    )
                    onCheckedChange(newValue)
                },
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (leadingIcon != null) {
                Box(
                    modifier = Modifier.padding(end = 4.dp).size(24.dp),
                    contentAlignment = Alignment.Center,
                ) { leadingIcon() }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                thumbContent = {
                    AnimatedContent(
                        targetState = checked,
                        transitionSpec = {
                            fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) togetherWith
                                fadeOut(motion.spec(GlassMotionSpecs.VeryFastFloat))
                        },
                        label = "switch_thumb_icon",
                    ) { isChecked ->
                        Icon(
                            imageVector = if (isChecked) Icons.Rounded.Check else Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = GlassTokens.TextOnAccent,
                    checkedTrackColor = GlassTokens.VioletPrimary,
                    checkedIconColor = GlassTokens.VioletPrimary,
                    uncheckedThumbColor = GlassTokens.TextSecondary,
                    uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                    uncheckedIconColor = GlassTokens.CanvasObsidian,
                    uncheckedBorderColor = Color.White.copy(alpha = 0.22f),
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSelectorItem(
    label: String,
    description: String,
    options: Map<String, String>,
    selectedKey: String,
    onSelectionChanged: (String) -> Unit,
    leadingIcon: @Composable () -> Unit,
) {
    var showSheet by remember { mutableStateOf(false) }
    val selectedOption = options[selectedKey] ?: selectedKey

    GlassCard(
        onClick = { showSheet = true },
        shape = GlassShapes.md,
        tier = GlassTier.Subtle,
        borderBrush = GlassTokens.SubtleBorderBrush,
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier.padding(end = 16.dp).size(24.dp),
                contentAlignment = Alignment.Center,
            ) { leadingIcon() }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassTokens.TextPrimary,
                )
                if (description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GlassTokens.TextSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                GlassSurface(
                    shape = GlassShapes.pill,
                    tier = GlassTier.Accent,
                    borderBrush = GlassTokens.VioletBorderBrush,
                ) {
                    Text(
                        text = selectedOption,
                        style = GlassTypography.chipLabel,
                        color = GlassTokens.VioletHighlight,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }

    if (showSheet) {
        GlassBottomSheet(
            onDismissRequest = { showSheet = false },
            title = label,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(options.entries.toList()) { (key, optionLabel) ->
                    val isSelected = key == selectedKey
                    val motion = LocalGlassMotion.current
                    val optionTextColor by animateColorAsState(
                        targetValue = if (isSelected) GlassTokens.TextPrimary else GlassTokens.TextSecondary,
                        animationSpec = motion.spec(GlassMotionSpecs.FastColor),
                        label = "selectorOptionTextColor",
                    )
                    GlassCard(
                        onClick = {
                            onSelectionChanged(key)
                            showSheet = false
                        },
                        shape = GlassShapes.md,
                        tier = if (isSelected) GlassTier.Accent else GlassTier.Subtle,
                        borderBrush = if (isSelected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = optionLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = optionTextColor,
                                modifier = Modifier.weight(1f),
                            )

                            AnimatedVisibility(
                                visible = isSelected,
                                enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                                    scaleIn(
                                        initialScale = 0.85f,
                                        animationSpec = motion.spec(GlassMotionSprings.standard()),
                                    ),
                                exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.common_selected),
                                    tint = GlassTokens.VioletHighlight,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SliderSettingsItem(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    valueText: (Float) -> String,
) {
    GlassSurface(
        shape = GlassShapes.md,
        tier = GlassTier.Subtle,
        borderBrush = GlassTokens.SubtleBorderBrush,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val formattedValue = valueText(value)
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = GlassTokens.TextPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                GlassSurface(
                    shape = GlassShapes.pill,
                    tier = GlassTier.Accent,
                    borderBrush = GlassTokens.VioletBorderBrush,
                ) {
                    Text(
                        text = formattedValue,
                        style = GlassTypography.chipLabel,
                        color = GlassTokens.VioletHighlight,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = valueRange,
                steps = steps,
                modifier = Modifier.semantics { stateDescription = formattedValue },
                colors = SliderDefaults.colors(
                    thumbColor = GlassTokens.VioletHighlight,
                    activeTrackColor = GlassTokens.VioletPrimary,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                    activeTickColor = Color.White.copy(alpha = 0.45f),
                    inactiveTickColor = Color.White.copy(alpha = 0.22f),
                ),
            )
        }
    }
}

@Composable
fun ActionSettingsItem(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    GlassSurface(
        shape = GlassShapes.md,
        tier = GlassTier.Subtle,
        borderBrush = GlassTokens.SubtleBorderBrush,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.padding(end = 16.dp).size(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }

                Column(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = GlassTokens.TextPrimary,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = GlassTokens.TextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            GlassTonalButton(
                onClick = onPrimaryAction,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(primaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (secondaryActionLabel != null && onSecondaryAction != null) {
                Spacer(modifier = Modifier.height(8.dp))
                GlassOutlinedButton(
                    onClick = onSecondaryAction,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(secondaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
