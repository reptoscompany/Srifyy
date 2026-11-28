package fr.spotifeur.presentation.components

import fr.spotifeur.presentation.screens.search.components.GenreTypography
import fr.spotifeur.utils.formatSongCount
import android.os.Trace
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Deselect
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import android.widget.Toast
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.focus.focusModifier
import kotlinx.coroutines.flow.first
import java.io.File
import kotlin.math.abs
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Topic
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.snapshots.SnapshotStateMap
import fr.spotifeur.R
import fr.spotifeur.data.model.Song
import fr.spotifeur.data.model.Album
import fr.spotifeur.data.model.Artist
import fr.spotifeur.data.model.Playlist
import fr.spotifeur.ui.theme.GoogleSansRounded
import fr.spotifeur.ui.theme.LocalSpotifeurDarkTheme
import fr.spotifeur.presentation.viewmodel.ColorSchemePair
import fr.spotifeur.presentation.viewmodel.PlayerViewModel
import fr.spotifeur.presentation.components.subcomps.AutoSizingTextToFill
import fr.spotifeur.presentation.components.subcomps.TightWrapText
import fr.spotifeur.utils.formatDuration
import fr.spotifeur.ui.theme.ExpTitleTypography
import fr.spotifeur.presentation.screens.TabAnimation
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassMotionDurations
import fr.spotifeur.ui.glass.GlassMotionSpecs
import fr.spotifeur.ui.glass.GlassMotionSprings
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassShimmerBox
import fr.spotifeur.ui.glass.GlassSurface
import fr.spotifeur.ui.glass.GlassTier
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassMotion
import androidx.compose.ui.graphics.lerp as lerpColor

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun AlbumGridItemRedesigned(
    album: Album,
    albumColorSchemePairFlow: StateFlow<ColorSchemePair?>,
    onClick: () -> Unit,
    isLoading: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    selectionIndex: Int? = null,
    onLongPress: () -> Unit = {},
    onSelectionToggle: () -> Unit = {}
) {
    val albumColorSchemePair by albumColorSchemePairFlow.collectAsStateWithLifecycle()
    val currentMaterialColorScheme = MaterialTheme.colorScheme

    val itemDesignColorScheme = remember(albumColorSchemePair, currentMaterialColorScheme) {
        albumColorSchemePair?.dark ?: currentMaterialColorScheme
    }

    val glassFooterBase = remember(itemDesignColorScheme) {
        lerpColor(GlassTokens.CharcoalDeep, itemDesignColorScheme.primaryContainer, 0.28f)
    }
    val motion = LocalGlassMotion.current
    val cardShape = GlassShapes.md
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.985f else 1f,
        animationSpec = motion.spec(GlassMotionSprings.snappy()),
        label = "albumGridSelectionScale"
    )

    if (isLoading) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            tier = GlassTier.Subtle,
            includeSheen = false,
        ) {
            Column {
                GlassShimmerBox(
                    modifier = Modifier
                        .aspectRatio(3f / 2f)
                        .fillMaxSize(),
                    shape = RoundedCornerShape(0.dp),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    GlassShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(18.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    GlassShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(14.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    GlassShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.4f)
                            .height(12.dp),
                        shape = RoundedCornerShape(4.dp),
                    )
                }
            }
        }
    } else {
        GlassCard(
            onClick = {
                if (isSelectionMode) {
                    onSelectionToggle()
                } else {
                    onClick()
                }
            },
            onLongClick = onLongPress,
            modifier = Modifier
                .fillMaxWidth()
                .scale(selectionScale),
            shape = cardShape,
            tier = if (isSelected) GlassTier.Accent else GlassTier.Standard,
            borderWidth = if (isSelected) 1.5.dp else 1.dp,
            borderBrush = if (isSelected) GlassTokens.VioletBorderBrush else GlassTokens.SpecularBorderBrush,
        ) {
            Box {
                Column(
                    modifier = Modifier.background(
                        color = glassFooterBase.copy(alpha = 0.85f),
                        shape = cardShape
                    )
                ) {
                    Box(contentAlignment = Alignment.BottomStart) {
                        var isLoadingImage by remember { mutableStateOf(true) }
                        SmartImage(
                            model = album.albumArtUriString,
                            contentDescription = stringResource(R.string.common_album_art_for_title, album.title),
                            contentScale = ContentScale.Crop,
                            targetSize = Size(256, 256),
                            modifier = Modifier
                                .aspectRatio(3f / 2f)
                                .fillMaxSize(),
                            onState = { state ->
                                isLoadingImage = state is AsyncImagePainter.State.Loading
                            }
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isLoadingImage,
                            enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)),
                            exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)),
                        ) {
                            GlassShimmerBox(
                                modifier = Modifier
                                    .aspectRatio(3f / 2f)
                                    .fillMaxSize(),
                                shape = RoundedCornerShape(0.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(3f / 2f)
                                .background(
                                    remember(glassFooterBase) {
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                glassFooterBase.copy(alpha = 0.92f)
                                            )
                                        )
                                    }
                                )
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = album.title,
                            style = GlassTypography.cardTitle,
                            color = GlassTokens.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = album.artist,
                            style = GlassTypography.cardSubtitle,
                            color = GlassTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (album.songCount > 0) {
                            Text(
                                text = formatSongCount(album.songCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = GlassTokens.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelectionMode && isSelected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                        scaleIn(initialScale = 0.8f, animationSpec = motion.spec(GlassMotionSprings.snappy())),
                    exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                        scaleOut(targetScale = 0.8f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(
                                color = GlassTokens.VioletPrimary,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = selectionIndex?.toString() ?: "✓",
                            color = GlassTokens.TextOnAccent,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun ArtistListItem(
    artist: Artist,
    onClick: () -> Unit,
    isLoading: Boolean = false,
    onLongPress: () -> Unit = {},
    useGlass: Boolean = false,
) {
    val compact = LocalCompactLists.current
    val motion = LocalGlassMotion.current
    val crossfadeMillis = motion.duration(GlassMotionDurations.Standard)
    if (useGlass) {
        GlassCard(
            onClick = onClick,
            onLongClick = onLongPress,
            modifier = Modifier.fillMaxWidth(),
            shape = GlassShapes.md,
            tier = GlassTier.Subtle,
            borderBrush = GlassTokens.SubtleBorderBrush,
        ) {
            Row(modifier = Modifier.padding(if (compact) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isLoading) {
                    GlassShimmerBox(
                        modifier = Modifier.size(if (compact) 36.dp else 48.dp),
                        shape = CircleShape,
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        GlassShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(18.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        GlassShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.3f)
                                .height(14.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 36.dp else 48.dp)
                            .clip(CircleShape)
                            .background(GlassTokens.FillAccent)
                            .border(0.75.dp, GlassTokens.VioletBorderBrush, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!artist.effectiveImageUrl.isNullOrEmpty()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(artist.effectiveImageUrl)
                                    .crossfade(crossfadeMillis)
                                    .build(),
                                contentDescription = artist.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.rounded_artist_24),
                                contentDescription = stringResource(R.string.common_artist),
                                modifier = Modifier.padding(8.dp),
                                tint = GlassTokens.VioletHighlight
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = artist.name,
                            style = GlassTypography.cardTitle,
                            color = GlassTokens.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.common_artist),
                            style = GlassTypography.cardSubtitle,
                            color = GlassTokens.TextSecondary
                        )
                    }
                }
            }
        }
    } else {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardDefaults.shape)
                .combinedClickable(onClick = onClick, onLongClick = onLongPress),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Row(modifier = Modifier.padding(if (compact) 7.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isLoading) {
                    // Skeleton loading state
                    ShimmerBox(
                        modifier = Modifier
                            .size(if (compact) 36.dp else 48.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.3f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 36.dp else 48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!artist.effectiveImageUrl.isNullOrEmpty()) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(artist.effectiveImageUrl)
                                    .crossfade(crossfadeMillis)
                                    .build(),
                                contentDescription = artist.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.rounded_artist_24),
                                contentDescription = stringResource(R.string.common_artist),
                                modifier = Modifier.padding(8.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(artist.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Artiste", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun AlbumListItem(
    album: Album,
    albumColorSchemePairFlow: StateFlow<ColorSchemePair?>,
    onClick: () -> Unit,
    isLoading: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    selectionIndex: Int? = null,
    onLongPress: () -> Unit = {},
    onSelectionToggle: () -> Unit = {},
    useGlass: Boolean = false,
) {
    val albumColorSchemePair by albumColorSchemePairFlow.collectAsStateWithLifecycle()
    val systemIsDark = LocalSpotifeurDarkTheme.current
    val currentMaterialColorScheme = MaterialTheme.colorScheme

    val itemDesignColorScheme = remember(albumColorSchemePair, systemIsDark, currentMaterialColorScheme, useGlass) {
        albumColorSchemePair?.let { pair ->
            if (useGlass || systemIsDark) pair.dark else pair.light
        } ?: currentMaterialColorScheme
    }

    val gradientBaseColor = if (useGlass) {
        lerpColor(GlassTokens.CharcoalDeep, itemDesignColorScheme.primaryContainer, 0.26f)
    } else {
        itemDesignColorScheme.primaryContainer
    }
    val onGradientColor = if (useGlass) GlassTokens.TextPrimary else itemDesignColorScheme.onPrimaryContainer
    val motion = LocalGlassMotion.current
    val cardShape = if (useGlass) GlassShapes.md else RoundedCornerShape(16.dp)
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.99f else 1f,
        animationSpec = motion.spec(GlassMotionSprings.snappy()),
        label = "albumListSelectionScale"
    )
    val selectionBorderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 0.dp,
        animationSpec = motion.spec(GlassMotionSpecs.FastDp),
        label = "albumListSelectionBorder"
    )

    if (isLoading) {
        if (useGlass) {
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (LocalCompactLists.current) 58.dp else 80.dp),
                shape = cardShape,
                tier = GlassTier.Subtle,
                includeSheen = false,
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    GlassShimmerBox(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .fillMaxHeight(),
                        shape = RoundedCornerShape(0.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        GlassShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(16.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        GlassShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(14.dp),
                            shape = RoundedCornerShape(4.dp),
                        )
                    }
                }
            }
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (LocalCompactLists.current) 58.dp else 80.dp),
                shape = cardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    ShimmerBox(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .fillMaxHeight()
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.6f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }
    } else if (useGlass) {
        GlassCard(
            onClick = {
                if (isSelectionMode) {
                    onSelectionToggle()
                } else {
                    onClick()
                }
            },
            onLongClick = onLongPress,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (LocalCompactLists.current) 62.dp else 88.dp)
                .scale(selectionScale),
            shape = cardShape,
            tier = if (isSelected) GlassTier.Accent else GlassTier.Standard,
            borderWidth = if (isSelected) 1.5.dp else 1.dp,
            borderBrush = if (isSelected) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .fillMaxHeight()
                    ) {
                        var isLoadingImage by remember { mutableStateOf(true) }
                        SmartImage(
                            model = album.albumArtUriString,
                            contentDescription = stringResource(R.string.common_album_art_for_title, album.title),
                            contentScale = ContentScale.Crop,
                            targetSize = Size(256, 256),
                            modifier = Modifier.fillMaxSize(),
                            onState = { state ->
                                isLoadingImage = state is AsyncImagePainter.State.Loading
                            }
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isLoadingImage,
                            enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)),
                            exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)),
                        ) {
                            GlassShimmerBox(
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(0.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            gradientBaseColor.copy(alpha = 0.88f)
                                        )
                                    )
                                )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(gradientBaseColor.copy(alpha = 0.88f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            val variableTextStyle = remember(album.id, album.title) {
                                GenreTypography.getGenreStyle(album.id.toString(), album.title)
                            }
                            Text(
                                text = album.title,
                                style = variableTextStyle.copy(fontSize = 20.sp),
                                color = GlassTokens.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = album.artist,
                                style = GlassTypography.cardSubtitle,
                                color = GlassTokens.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (album.songCount > 0) {
                                Text(
                                    text = formatSongCount(album.songCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlassTokens.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = isSelectionMode && isSelected,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                        scaleIn(initialScale = 0.8f, animationSpec = motion.spec(GlassMotionSprings.snappy())),
                    exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                        scaleOut(targetScale = 0.8f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                color = GlassTokens.VioletPrimary,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = selectionIndex?.toString() ?: "✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = GlassTokens.TextOnAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    } else {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (LocalCompactLists.current) 62.dp else 88.dp)
                .scale(selectionScale)
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = selectionBorderWidth,
                            color = MaterialTheme.colorScheme.primary,
                            shape = cardShape
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(cardShape)
                .combinedClickable(
                    onClick = {
                        if (isSelectionMode) {
                            onSelectionToggle()
                        } else {
                            onClick()
                        }
                    },
                    onLongClick = onLongPress
                ),
            shape = cardShape,
            colors = CardDefaults.cardColors(containerColor = itemDesignColorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // LEFT: Album Art
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .fillMaxHeight()
                    ) {
                        var isLoadingImage by remember { mutableStateOf(true) }
                        SmartImage(
                            model = album.albumArtUriString,
                            contentDescription = stringResource(R.string.common_album_art_for_title, album.title),
                            contentScale = ContentScale.Crop,
                            targetSize = Size(256, 256),
                            modifier = Modifier.fillMaxSize(),
                            onState = { state ->
                                isLoadingImage = state is AsyncImagePainter.State.Loading
                            }
                        )
                        if (isLoadingImage) {
                            ShimmerBox(modifier = Modifier.fillMaxSize())
                        }

                        // Gradient Overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            gradientBaseColor
                                        )
                                    )
                                )
                        )
                    }

                    // MIDDLE: Solid Background
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(gradientBaseColor)
                    ) {
                        // Text on top of the gradient/solid background
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            val variableTextStyle = remember(album.id, album.title) {
                                GenreTypography.getGenreStyle(album.id.toString(), album.title)
                            }

                            Text(
                                album.title,
                                style = variableTextStyle.copy(fontSize = 22.sp),
                                color = onGradientColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(
                                modifier = Modifier.height(4.dp)
                            )
                            Text(
                                album.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = onGradientColor.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (album.songCount > 0) Text(
                                formatSongCount(album.songCount),
                                style = MaterialTheme.typography.bodySmall,
                                color = onGradientColor.copy(alpha = 0.7f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (isSelectionMode && isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = selectionIndex?.toString() ?: "✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlaylistItem(
    playlist: Playlist,
    onClick: () -> Unit,
    isAddingToPlaylist: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    selectionIndex: Int = -1,
    onLongPress: () -> Unit = {},
    onPlaylistSelectionToggle: () -> Unit = {}
) {
    val motion = LocalGlassMotion.current
    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 0.98f else 1f,
        animationSpec = motion.spec(GlassMotionSprings.snappy()),
        label = "playlistSelectionScaleAnimation"
    )

    val compact = LocalCompactLists.current
    val crossfadeMillis = motion.duration(GlassMotionDurations.Standard)
    val tier = when {
        isAddingToPlaylist -> GlassTier.Elevated
        isSelected -> GlassTier.Accent
        else -> GlassTier.Subtle
    }
    val artShape = if (compact) GlassShapes.xs else GlassShapes.sm

    GlassCard(
        onClick = {
            if (isSelectionMode) {
                onPlaylistSelectionToggle()
            } else {
                onClick()
            }
        },
        onLongClick = onLongPress,
        modifier = Modifier
            .fillMaxWidth()
            .scale(selectionScale),
        shape = GlassShapes.md,
        tier = tier,
        borderWidth = if (isSelected && !isAddingToPlaylist) 1.5.dp else 1.dp,
        borderBrush = if (isSelected && !isAddingToPlaylist) GlassTokens.VioletBorderBrush else GlassTokens.SubtleBorderBrush,
    ) {
        Row(
            modifier = Modifier.padding(if (compact) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmartImage(
                model = playlist.coverImageUri,
                contentDescription = null,
                shape = artShape,
                modifier = Modifier
                    .size(if (compact) 42.dp else 62.dp)
                    .border(0.75.dp, GlassTokens.SubtleBorderBrush, artShape),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.width(if (compact) 12.dp else 16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = playlist.name,
                        style = (if (compact) GlassTypography.cardTitle.copy(fontSize = 14.sp) else GlassTypography.cardTitle),
                        color = GlassTokens.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (playlist.id.startsWith("local:")) LocalBadge(Modifier.padding(start = 8.dp))
                    if (playlist.id.startsWith("ytm:playlist:")) SourceBadge(fr.spotifeur.data.MusicSource.YouTubeMusic, Modifier.padding(start = 8.dp))
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = playlist.description.ifBlank { stringResource(R.string.search_history_kind_playlist) },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = GlassTypography.cardSubtitle,
                    color = GlassTokens.TextSecondary
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isSelected && isSelectionMode,
                enter = fadeIn(motion.spec(GlassMotionSpecs.VeryFastFloat)) +
                    scaleIn(initialScale = 0.8f, animationSpec = motion.spec(GlassMotionSprings.snappy())),
                exit = fadeOut(motion.spec(GlassMotionSpecs.FastExitFloat)) +
                    scaleOut(targetScale = 0.8f, animationSpec = motion.spec(GlassMotionSpecs.FastExitFloat)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(
                                color = GlassTokens.VioletPrimary,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectionIndex >= 0) {
                            Text(
                                text = (selectionIndex + 1).toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = GlassTokens.TextOnAccent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = GlassTokens.TextOnAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
