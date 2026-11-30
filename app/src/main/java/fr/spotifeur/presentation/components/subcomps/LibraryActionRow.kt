package fr.spotifeur.presentation.components.subcomps

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.spotifeur.R
import fr.spotifeur.ui.glass.GlassMotionDurations
import fr.spotifeur.ui.glass.GlassMotionEasing
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.glass.glassPressScale

val defaultShape = RoundedCornerShape(26.dp) // Fallback shape
val genHeight = 42.dp
private val ActionFullShape = RoundedCornerShape(26.dp)
private val ActionSplitLeftShape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 8.dp, bottomEnd = 8.dp)
private val ActionSplitRightShape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 26.dp, bottomEnd = 26.dp)
private val ActionLocateShape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp, topEnd = 8.dp, bottomEnd = 8.dp)

@Composable
fun LibraryActionRow(
    onMainActionClick: () -> Unit,
    iconRotation: Float,
    onSortClick: () -> Unit,
    onLocateClick: () -> Unit = {},
    showSortButton: Boolean,
    showLocateButton: Boolean = false,
    showImportButton: Boolean = true,
    isPlaylistTab: Boolean,
    onImportM3uClick: () -> Unit = {},
    isFoldersTab: Boolean = false,
    modifier: Modifier = Modifier,
    isShuffleEnabled: Boolean = false,
) {
    val shouldShowImport = isPlaylistTab && showImportButton
    val motion = LocalGlassMotion.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp),
        horizontalArrangement = Arrangement.Absolute.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedContent(
            targetState = isFoldersTab,
            label = "ActionRowContent",
            transitionSpec = {
                val enterTween = motion.transitionTween<androidx.compose.ui.unit.IntOffset>(
                    durationMillis = GlassMotionDurations.Standard,
                    easing = GlassMotionEasing.Decelerate,
                )
                val exitTween = motion.transitionTween<androidx.compose.ui.unit.IntOffset>(
                    durationMillis = GlassMotionDurations.Fast,
                    easing = GlassMotionEasing.Accelerate,
                )
                if (targetState) { // Transition to Folders (Breadcrumbs)
                    slideInVertically(animationSpec = enterTween) { height -> height } +
                        fadeIn(motion.spec(GlassMotionSpecs.FastFloat)) togetherWith
                        slideOutVertically(animationSpec = exitTween) { height -> -height } +
                        fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat))
                } else { // Transition to other tabs (Buttons)
                    slideInVertically(animationSpec = enterTween) { height -> -height } +
                        fadeIn(motion.spec(GlassMotionSpecs.FastFloat)) togetherWith
                        slideOutVertically(animationSpec = exitTween) { height -> height } +
                        fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat))
                }
            },
            modifier = Modifier.weight(1f)
        ) { isFolders ->
            if (isFolders) {
                Spacer(Modifier.width(0.dp))
            } else {
                val newButtonEndCorner by animateDpAsState(
                    targetValue = if (shouldShowImport) 8.dp else 26.dp,
                    animationSpec = motion.spec(GlassMotionSpecs.FastDp),
                    label = "NewButtonEndCorner"
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val primaryShape = when (newButtonEndCorner) {
                        8.dp -> ActionSplitLeftShape
                        26.dp -> ActionFullShape
                        else -> remember(newButtonEndCorner) {
                            RoundedCornerShape(
                                topStart = 26.dp, bottomStart = 26.dp,
                                topEnd = newButtonEndCorner, bottomEnd = newButtonEndCorner
                            )
                        }
                    }
                    val accentedPrimary = isPlaylistTab || isShuffleEnabled
                    val icon = if (isPlaylistTab) Icons.AutoMirrored.Rounded.PlaylistAdd else Icons.Rounded.Shuffle
                    val text = if (isPlaylistTab) {
                        stringResource(R.string.library_action_new)
                    } else {
                        stringResource(R.string.common_shuffle)
                    }
                    val contentDesc = if (isPlaylistTab) {
                        stringResource(R.string.library_cd_create_new_playlist)
                    } else {
                        stringResource(R.string.common_shuffle_play)
                    }

                    val primaryInteraction = remember { MutableInteractionSource() }
                    GlassSurface(
                        modifier = Modifier
                            .height(genHeight)
                            .glassPressScale(primaryInteraction)
                            .clip(primaryShape)
                            .clickable(
                                interactionSource = primaryInteraction,
                                indication = null,
                                onClick = onMainActionClick,
                            ),
                        shape = primaryShape,
                        tier = if (accentedPrimary) GlassTier.Accent else GlassTier.Elevated,
                        borderWidth = 1.dp,
                        borderBrush = if (accentedPrimary) GlassTokens.VioletBorderBrush else GlassTokens.SpecularBorderBrush,
                    ) {
                        Row(
                            modifier = Modifier
                                .height(genHeight)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = contentDesc,
                                tint = if (accentedPrimary) GlassTokens.VioletHighlight else GlassTokens.TextPrimary,
                                modifier = Modifier.size(20.dp).rotate(iconRotation)
                            )
                            Text(
                                modifier = Modifier.animateContentSize(
                                    animationSpec = motion.spec(GlassMotionSprings.standard())
                                ),
                                text = text,
                                overflow = TextOverflow.Ellipsis,
                                style = GlassTypography.buttonLabel,
                                color = GlassTokens.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = shouldShowImport,
                        enter = fadeIn(motion.spec(GlassMotionSpecs.FastFloat)) + expandHorizontally(
                            expandFrom = Alignment.Start,
                            clip = false,
                            animationSpec = motion.spec(GlassMotionSprings.standard())
                        ),
                        exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) + shrinkHorizontally(
                            shrinkTowards = Alignment.Start,
                            clip = false,
                            animationSpec = motion.spec(GlassMotionSprings.snappy())
                        )
                    ) {
                        val importShape = ActionSplitRightShape
                        Row(modifier = Modifier.height(genHeight), verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(8.dp))

                            val importInteraction = remember { MutableInteractionSource() }
                            GlassSurface(
                                modifier = Modifier
                                    .height(genHeight)
                                    .glassPressScale(importInteraction)
                                    .clip(importShape)
                                    .clickable(
                                        interactionSource = importInteraction,
                                        indication = null,
                                        onClick = onImportM3uClick,
                                    ),
                                shape = importShape,
                                tier = GlassTier.Standard,
                                borderWidth = 1.dp,
                                borderBrush = GlassTokens.SubtleBorderBrush,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(genHeight)
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.rounded_upload_file_24),
                                        contentDescription = stringResource(R.string.library_cd_import_m3u_playlist),
                                        tint = GlassTokens.TextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.common_import),
                                        overflow = TextOverflow.Ellipsis,
                                        style = GlassTypography.buttonLabel,
                                        color = GlassTokens.TextPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }


        Spacer(modifier = Modifier.width(8.dp))

        if (showSortButton) {
            val outerCorner = 26.dp

            val sortStartCorner by animateDpAsState(
                targetValue = if (showLocateButton) 8.dp else outerCorner,
                animationSpec = motion.spec(GlassMotionSpecs.FastDp),
                label = "SortStartCorner"
            )
            val locateEndCorner = 8.dp
            val gapBetweenLocateAndNext by animateDpAsState(
                targetValue = if (showLocateButton) 4.dp else 0.dp,
                animationSpec = motion.spec(GlassMotionSpecs.FastDp),
                label = "GapLocate"
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = showLocateButton,
                    enter = slideInHorizontally(
                        animationSpec = motion.transitionTween(GlassMotionDurations.Fast, GlassMotionEasing.Decelerate),
                        initialOffsetX = { it / 2 },
                    ) + fadeIn(motion.spec(GlassMotionSpecs.FastFloat)),
                    exit = slideOutHorizontally(
                        animationSpec = motion.transitionTween(GlassMotionDurations.Fast, GlassMotionEasing.Accelerate),
                        targetOffsetX = { it / 2 },
                    ) + fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)),
                ) {
                    val locateShape = RoundedCornerShape(
                        topStart = outerCorner,
                        bottomStart = outerCorner,
                        topEnd = locateEndCorner,
                        bottomEnd = locateEndCorner
                    )
                    val locateInteraction = remember { MutableInteractionSource() }
                    GlassSurface(
                        modifier = Modifier
                            .size(genHeight)
                            .glassPressScale(locateInteraction)
                            .clip(locateShape)
                            .clickable(
                                interactionSource = locateInteraction,
                                indication = null,
                                onClick = onLocateClick,
                            ),
                        shape = locateShape,
                        tier = GlassTier.Standard,
                        borderWidth = 1.dp,
                        borderBrush = GlassTokens.SubtleBorderBrush,
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = stringResource(R.string.library_cd_locate_current_song),
                                tint = GlassTokens.TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(gapBetweenLocateAndNext))

                val sortShape = RoundedCornerShape(
                    topStart = sortStartCorner,
                    bottomStart = sortStartCorner,
                    topEnd = outerCorner,
                    bottomEnd = outerCorner
                )
                val sortInteraction = remember { MutableInteractionSource() }
                GlassSurface(
                    modifier = Modifier
                        .size(genHeight)
                        .glassPressScale(sortInteraction)
                        .clip(sortShape)
                        .clickable(
                            interactionSource = sortInteraction,
                            indication = null,
                            onClick = onSortClick,
                        ),
                    shape = sortShape,
                    tier = GlassTier.Standard,
                    borderWidth = 1.dp,
                    borderBrush = GlassTokens.SubtleBorderBrush,
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = stringResource(R.string.library_cd_sort_options),
                            tint = GlassTokens.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
