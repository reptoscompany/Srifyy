package fr.spotifeur.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.spotifeur.R
import fr.spotifeur.data.equalizer.EqualizerPreset
import fr.spotifeur.ui.glass.GlassBackdrop
import fr.spotifeur.ui.glass.GlassButton
import fr.spotifeur.ui.glass.GlassCircleIconButton
import fr.spotifeur.ui.glass.GlassDialog
import fr.spotifeur.ui.glass.GlassMotionDurations
import fr.spotifeur.ui.glass.GlassMotionEasing
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.LocalGlassMotion
import fr.spotifeur.ui.theme.GoogleSansRounded
import kotlinx.coroutines.launch
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ReorderPresetsSheet(
    visible: Boolean,
    allAvailablePresets: List<EqualizerPreset>,
    pinnedPresetsNames: List<String>,
    onSave: (List<String>) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        GlassDialog(
            onDismissRequest = { showResetDialog = false },
            title = stringResource(R.string.equalizer_reset_presets_title),
            confirmButton = {
                GlassButton(
                    onClick = {
                        onReset()
                        showResetDialog = false
                        onDismiss()
                    },
                    brush = GlassTokens.DestructiveButtonBrush,
                    contentColor = GlassTokens.TextError,
                ) {
                    Text(stringResource(R.string.common_reset), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(
                        stringResource(R.string.common_cancel),
                        color = GlassTokens.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        ) {
            Text(
                text = stringResource(R.string.equalizer_reset_presets_message),
                style = MaterialTheme.typography.bodyMedium,
                color = GlassTokens.TextSecondary,
            )
        }
    }
    
    // Data class for preset items
    data class PresetItem(val preset: EqualizerPreset, val isPinned: Boolean)

    // Initial state: Pinned presets (in order) + Unpinned presets (rest)
    val initialList = remember(allAvailablePresets, pinnedPresetsNames) {
        val pinned = pinnedPresetsNames.mapNotNull { name -> 
            allAvailablePresets.find { it.name == name }?.let { PresetItem(it, true) }
        }
        val unpinned = allAvailablePresets.filter { !pinnedPresetsNames.contains(it.name) }
            .map { PresetItem(it, false) }
        pinned + unpinned
    }

    var localItems by remember { mutableStateOf(initialList) }
    
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(
        onMove = { from, to ->
            localItems = localItems.toMutableList().apply {
                add(to.index, removeAt(from.index))
            }
        },
        lazyListState = listState
    )
    
    // Helper to toggle pin
    fun togglePin(item: PresetItem) {
        val newItem = item.copy(isPinned = !item.isPinned)
        val index = localItems.indexOf(item)
        if (index != -1) {
            val newList = localItems.toMutableList()
            newList[index] = newItem
            localItems = newList
        }
    }

    // Fullscreen dialog with animation
    val motion = LocalGlassMotion.current
    val transitionState = remember { MutableTransitionState(motion.reducedMotion && visible) }
    transitionState.targetState = visible

    if (transitionState.currentState || transitionState.targetState) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
        AnimatedVisibility(
            visibleState = transitionState,
            enter = slideInVertically(
                initialOffsetY = { it / 6 },
                animationSpec = motion.transitionTween(GlassMotionDurations.Standard, GlassMotionEasing.Decelerate),
            ) + fadeIn(animationSpec = motion.spec(GlassMotionSpecs.FastFloat)),
            exit = slideOutVertically(
                targetOffsetY = { it / 6 },
                animationSpec = motion.transitionTween(GlassMotionDurations.Fast, GlassMotionEasing.Accelerate),
            ) + fadeOut(animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
            label = "manage_presets_dialog"
        ) {
            GlassBackdrop(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    topBar = {
                        CenterAlignedTopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent
                            ),
                            title = {
                                Text(
                                    text = stringResource(R.string.equalizer_manage_presets_title),
                                    fontFamily = GoogleSansRounded,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 22.sp,
                                        textGeometricTransform = TextGeometricTransform(scaleX = 1.08f),
                                    ),
                                    color = GlassTokens.TextPrimary,
                                )
                            },
                            navigationIcon = {
                                GlassCircleIconButton(
                                    modifier = Modifier.padding(start = 8.dp),
                                    onClick = onDismiss,
                                    contentDescription = stringResource(R.string.common_close),
                                    size = 40.dp,
                                    tier = GlassTier.Subtle,
                                    borderBrush = GlassTokens.SpecularBorderBrush,
                                    contentColor = GlassTokens.TextPrimary,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            },
                            actions = {
                                GlassCircleIconButton(
                                    modifier = Modifier.padding(end = 8.dp),
                                    onClick = { showResetDialog = true },
                                    contentDescription = stringResource(R.string.equalizer_cd_reset_presets_default),
                                    size = 40.dp,
                                    tier = GlassTier.Subtle,
                                    containerColor = GlassTokens.FillErrorFallback,
                                    borderBrush = GlassTokens.ErrorBorderBrush,
                                    contentColor = GlassTokens.TextError,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.outline_restart_alt_24),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        )
                    },
                    contentWindowInsets = WindowInsets.systemBars,
                    floatingActionButton = {
                        GlassButton(
                            modifier = Modifier.padding(end = 12.dp),
                            onClick = {
                                scope.launch {
                                    val newPinnedNames = localItems.filter { it.isPinned }.map { it.preset.name }
                                    onSave(newPinnedNames)
                                    onDismiss()
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(R.string.common_done),
                            )
                            Text(text = stringResource(R.string.common_done))
                        }
                    },
                    containerColor = Color.Transparent
                ) { innerPadding ->
                    Box {
                        Column(
                            modifier = Modifier
                                .padding(innerPadding)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Description
                            Text(
                                text = stringResource(R.string.equalizer_presets_drag_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GlassTokens.TextSecondary,
                                modifier = Modifier.padding(horizontal = 18.dp)
                            )

                            // Preset list
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                contentPadding = PaddingValues(
                                    top = 8.dp,
                                    bottom = 100.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(localItems, key = { it.preset.name }) { item ->
                                    ReorderableItem(reorderableState, key = item.preset.name) { isDragging ->
                                        val elevation = if (isDragging) 8.dp else 0.dp
                                        val itemShape = AbsoluteSmoothCornerShape(
                                            cornerRadiusTR = 20.dp,
                                            smoothnessAsPercentTL = 60,
                                            cornerRadiusTL = 20.dp,
                                            smoothnessAsPercentTR = 60,
                                            cornerRadiusBR = 20.dp,
                                            smoothnessAsPercentBL = 60,
                                            cornerRadiusBL = 20.dp,
                                            smoothnessAsPercentBR = 60
                                        )

                                        val bgColor by animateColorAsState(
                                            targetValue = when {
                                                isDragging -> GlassTokens.FillElevatedFallback
                                                item.isPinned -> GlassTokens.FillAccentFallback
                                                else -> GlassTokens.FillSubtleFallback
                                            },
                                            label = "bgColor"
                                        )

                                        val contentColor by animateColorAsState(
                                            targetValue = if (item.isPinned)
                                                GlassTokens.TextPrimary
                                            else
                                                GlassTokens.TextSecondary,
                                            label = "contentColor"
                                        )

                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(itemShape)
                                                .clickable { togglePin(item) },
                                            shadowElevation = elevation,
                                            color = bgColor,
                                            border = BorderStroke(
                                                width = if (item.isPinned) 1.dp else 0.75.dp,
                                                brush = if (isDragging) GlassTokens.SpotlightBorderBrush else if (item.isPinned) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
                                            ),
                                            shape = itemShape
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Drag Handle
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (item.isPinned)
                                                                GlassTokens.FillAccentFallback
                                                            else
                                                                Color.White.copy(alpha = 0.08f)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragIndicator,
                                                        contentDescription = stringResource(R.string.equalizer_cd_reorder),
                                                        modifier = if (item.isPinned) Modifier.draggableHandle() else Modifier,
                                                        tint = if (item.isPinned)
                                                            GlassTokens.VioletHighlight
                                                        else
                                                            GlassTokens.TextMuted
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(14.dp))

                                                Text(
                                                    text = item.preset.displayName,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = if (item.isPinned) FontWeight.SemiBold else FontWeight.Normal,
                                                    modifier = Modifier.weight(1f),
                                                    color = contentColor
                                                )

                                                // Visibility Toggle
                                                IconButton(
                                                    onClick = { togglePin(item) },
                                                ) {
                                                    Icon(
                                                        imageVector = if (item.isPinned)
                                                            Icons.Rounded.Visibility
                                                        else
                                                            Icons.Rounded.VisibilityOff,
                                                        contentDescription = if (item.isPinned) {
                                                            stringResource(R.string.equalizer_cd_visible)
                                                        } else {
                                                            stringResource(R.string.equalizer_cd_hidden)
                                                        },
                                                        tint = if (item.isPinned)
                                                            GlassTokens.VioletHighlight
                                                        else
                                                            GlassTokens.TextMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
                                .height(90.dp)
                                .background(
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            GlassTokens.CanvasObsidian
                                        )
                                    )
                                )
                        )
                    }
                }
            }
        }

        }
    }
}
