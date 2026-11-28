package fr.spotifeur.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.spotifeur.R
import fr.spotifeur.data.preferences.DetailAction
import fr.spotifeur.data.preferences.DetailPage
import fr.spotifeur.presentation.viewmodel.PlayerViewModel
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.glass.glassPressScale

/** One button a page can offer: in the bar when the layout shows it, in the ⋮ menu otherwise. */
internal data class ActionSpec(
    val action: DetailAction,
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
)

/** The page's buttons, in the order and split chosen in Settings → Album and playlist pages. */
@Composable
internal fun DetailActionBar(page: DetailPage, actions: List<ActionSpec>, ui: PlayerViewModel) {
    val settings by ui.settings.collectAsStateWithLifecycle()
    val available = actions.associateBy { it.action }
    val ordered = settings.actions(page).mapNotNull { slot -> available[slot.action]?.let { it to slot.shown } }
    val bar = ordered.filter { it.second }.map { it.first }
    val menu = ordered.filterNot { it.second }.map { it.first }
    var expanded by remember { mutableStateOf(false) }
    val motion = LocalGlassMotion.current
    FlowRow(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        bar.forEach { spec ->
            val interaction = remember { MutableInteractionSource() }
            val borderBrush = when {
                spec.selected -> GlassTokens.VioletBorderBrush
                spec.destructive -> GlassTokens.ErrorBorderBrush
                else -> GlassTokens.SpecularBorderBrush
            }
            val containerColor by animateColorAsState(
                targetValue = when {
                    spec.selected -> GlassTokens.FillAccent
                    spec.destructive -> GlassTokens.FillErrorFallback
                    else -> GlassTokens.FillSubtle
                },
                animationSpec = motion.spec(GlassMotionSpecs.FastColor),
                label = "detailActionContainer_${spec.action.name}",
            )
            val contentColor by animateColorAsState(
                targetValue = when {
                    spec.selected -> GlassTokens.VioletHighlight
                    spec.destructive -> GlassTokens.TextError
                    else -> GlassTokens.TextPrimary
                },
                animationSpec = motion.spec(GlassMotionSpecs.FastColor),
                label = "detailActionContent_${spec.action.name}",
            )
            FilledTonalIconButton(
                onClick = spec.onClick,
                enabled = spec.enabled,
                interactionSource = interaction,
                modifier = Modifier
                    .glassPressScale(interaction, enabled = spec.enabled)
                    .border(
                        width = if (spec.selected) 1.dp else 0.75.dp,
                        brush = borderBrush,
                        shape = CircleShape,
                    ),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                    disabledContainerColor = GlassTokens.FillSubtle.copy(alpha = 0.45f),
                    disabledContentColor = GlassTokens.TextMuted,
                ),
            ) {
                AnimatedContent(
                    targetState = spec.icon,
                    transitionSpec = {
                        (fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                            scaleIn(initialScale = 0.85f, animationSpec = motion.spec(GlassMotionSprings.snappy())))
                            .togetherWith(
                                fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                                    scaleOut(targetScale = 0.85f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat))
                            )
                    },
                    label = "detailActionIcon_${spec.action.name}",
                ) { targetIcon ->
                    Icon(targetIcon, spec.label)
                }
            }
        }
        if (menu.isNotEmpty()) Box {
            val menuInteraction = remember { MutableInteractionSource() }
            FilledTonalIconButton(
                onClick = { expanded = true },
                interactionSource = menuInteraction,
                modifier = Modifier
                    .glassPressScale(menuInteraction)
                    .border(0.75.dp, GlassTokens.SpecularBorderBrush, CircleShape),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = GlassTokens.FillSubtle,
                    contentColor = GlassTokens.TextPrimary,
                ),
            ) {
                Icon(Icons.Rounded.MoreVert, stringResource(R.string.detail_more_actions))
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = GlassShapes.md,
                containerColor = GlassTokens.FillElevatedFallback,
                border = BorderStroke(1.dp, GlassTokens.SpecularBorderBrush),
            ) {
                menu.forEach { spec ->
                    DropdownMenuItem(
                        text = { Text(spec.label) },
                        leadingIcon = { Icon(spec.icon, null) },
                        enabled = spec.enabled,
                        colors = if (spec.destructive) MenuDefaults.itemColors(
                            textColor = GlassTokens.TextError, leadingIconColor = GlassTokens.TextError
                        ) else MenuDefaults.itemColors(
                            textColor = GlassTokens.TextPrimary, leadingIconColor = GlassTokens.TextSecondary,
                            disabledTextColor = GlassTokens.TextMuted, disabledLeadingIconColor = GlassTokens.TextMuted,
                        ),
                        onClick = { expanded = false; spec.onClick() },
                    )
                }
            }
        }
    }
}

/** The download button of a page, reflecting what is already kept on the device. */
@Composable
internal fun downloadAction(ui: PlayerViewModel, item: fr.spotifeur.data.Music): ActionSpec {
    val collections by ui.downloadCollections.collectAsStateWithLifecycle()
    val preparations by ui.downloadPreparations.collectAsStateWithLifecycle()
    val progress = collections[item.id]
    val complete = progress?.isComplete == true
    val requested = progress != null || item.id in preparations
    return ActionSpec(
        DetailAction.DOWNLOAD,
        if (complete) Icons.Rounded.DownloadForOffline else Icons.Outlined.DownloadForOffline,
        stringResource(if (complete) R.string.download_remove else if (requested) R.string.download_cancel else R.string.download_action),
        onClick = { ui.toggleDownloadItem(item) }, selected = complete,
    )
}

/** Names of the buttons in Settings. */
@Composable
internal fun actionName(action: DetailAction): String = stringResource(when (action) {
    DetailAction.DOWNLOAD -> R.string.download_action
    DetailAction.ADD_TRACKS -> R.string.playlist_add_tracks
    DetailAction.SAVE -> R.string.saved_add
    DetailAction.PIN -> R.string.pin_add
    DetailAction.RADIO -> R.string.radio
    DetailAction.SHARE -> R.string.detail_share
    DetailAction.SORT -> R.string.playlist_sort
    DetailAction.REORDER -> R.string.reorder
    DetailAction.EDIT -> R.string.detail_edit
    DetailAction.EXPORT -> R.string.playlist_export_csv
    DetailAction.CONVERT -> R.string.convert_to
    DetailAction.DELETE -> R.string.playlist_delete
})
