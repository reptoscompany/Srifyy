package fr.spotifeur.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.size.Size
import fr.spotifeur.data.Music
import fr.spotifeur.data.MusicKind
import fr.spotifeur.data.preferences.ShelfStyle
import fr.spotifeur.presentation.components.SmartImage
import fr.spotifeur.presentation.components.SmartImageCompactListTargetSize
import fr.spotifeur.presentation.viewmodel.PlayerViewModel
import fr.spotifeur.ui.glass.GlassCard
import fr.spotifeur.ui.glass.GlassShapes
import fr.spotifeur.ui.glass.GlassTokens
import fr.spotifeur.ui.glass.GlassTypography
import fr.spotifeur.ui.glass.LocalGlassCapabilities
import fr.spotifeur.ui.glass.glassDecorativeBlur

private val HomeArtworkLargeTargetSize = Size(384, 384)

@Composable
internal fun HomeArtwork(
    item: Music,
    ui: PlayerViewModel,
    shape: Shape,
    modifier: Modifier = Modifier,
    compactTarget: Boolean = false,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(GlassTokens.ArtworkFallbackBg),
        contentAlignment = Alignment.Center,
    ) {
        when {
            item.id == ui.likedSongs.id -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(GlassTokens.LikedArtworkBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Favorite, null, Modifier.size(32.dp), tint = GlassTokens.TextPrimary)
                }
            }
            item.imageUrl == null -> {
                Icon(Icons.Rounded.MusicNote, null, Modifier.size(30.dp), tint = GlassTokens.TextMuted)
            }
            else -> {
                SmartImage(
                    model = item.imageUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    shape = shape,
                    targetSize = if (compactTarget) SmartImageCompactListTargetSize else HomeArtworkLargeTargetSize,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private val BlurredCoverFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply {
        setToSaturation(1.35f)
        timesAssign(ColorMatrix().apply { setToScale(0.38f, 0.38f, 0.38f, 1f) })
    }
)

/**
 * Translucent glass backdrop tinted by album art.
 *
 * Uses live RenderEffect blur only when [allowLiveBlur] is true (e.g. hero spotlight) and blur
 * capabilities are enabled. Repeating scrolling items render a smooth cached palette gradient
 * from [ui] (`getAlbumColorSchemeFlow`) with zero live blur passes and zero bitmap text bleed,
 * and fall back to higher-opacity charcoal fills when blur is disabled or on API <31.
 */
@Composable
internal fun BoxScope.BlurredCover(
    imageUrl: String?,
    ui: PlayerViewModel? = null,
    disableBlur: Boolean = false,
    allowLiveBlur: Boolean = false,
) {
    val capabilities = LocalGlassCapabilities.current
    val blurAvailable = capabilities.blurEnabled && !disableBlur
    val useLiveBlur = blurAvailable && allowLiveBlur
    val baseColor = if (blurAvailable) GlassTokens.CharcoalDeep else GlassTokens.FillStandardFallback

    if (useLiveBlur && imageUrl != null) {
        Box(
            Modifier
                .matchParentSize()
                .background(baseColor)
        )
        SmartImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            targetSize = Size(144, 144),
            colorFilter = BlurredCoverFilter,
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer {
                    scaleX = 1.65f
                    scaleY = 1.65f
                    alpha = 0.88f
                }
                .glassDecorativeBlur(radius = 36.dp, enabled = true),
        )
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(GlassTokens.BlurredCoverVeil)
                    drawRect(GlassTokens.SpecularSheenBrush)
                }
        )
    } else if (imageUrl != null && ui != null) {
        val scheme by remember(imageUrl, ui) {
            ui.getAlbumColorSchemeFlow(imageUrl)
        }.collectAsStateWithLifecycle()
        val dark = scheme?.dark
        val topTint = dark?.primaryContainer ?: GlassTokens.VioletDeep
        val glowTint = dark?.primary ?: GlassTokens.VioletAccent
        val alphaTop = if (blurAvailable) 0.56f else 0.24f
        val alphaGlow = if (blurAvailable) 0.20f else 0.08f
        val coverGradientBrush = remember(topTint, glowTint, alphaTop, alphaGlow) {
            Brush.linearGradient(
                colors = listOf(
                    topTint.copy(alpha = alphaTop),
                    glowTint.copy(alpha = alphaGlow),
                    GlassTokens.CharcoalDeep.copy(alpha = 0.90f),
                )
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(baseColor)
                    drawRect(coverGradientBrush)
                    drawRect(GlassTokens.BlurredCoverVeil)
                    drawRect(GlassTokens.SpecularSheenBrush)
                }
        )
    } else {
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(baseColor)
                    drawRect(GlassTokens.ArtFallbackBrush)
                    drawRect(GlassTokens.BlurredCoverVeil)
                    drawRect(GlassTokens.SpecularSheenBrush)
                }
        )
    }
}

@Composable
private fun GlassCardTexts(item: Music, centered: Boolean, modifier: Modifier) {
    Column(modifier) {
        Text(
            text = item.title,
            modifier = Modifier.fillMaxWidth(),
            style = GlassTypography.cardTitle,
            color = GlassTokens.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
        Text(
            text = item.subtitle.ifBlank { item.kind.label },
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            style = GlassTypography.cardSubtitle,
            color = GlassTokens.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
    }
}

/** Liquid Glass square artwork card with atmospheric continuation and hairline highlight. */
@Composable
internal fun ShelfCoverCard(
    item: Music,
    ui: PlayerViewModel,
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    disableBlur: Boolean = false,
    large: Boolean = false,
) {
    val round = item.kind == MusicKind.Artist
    val shape = if (large) GlassShapes.lg else GlassShapes.md
    val artShape = if (round) CircleShape else if (large) RoundedCornerShape(20.dp) else GlassShapes.sm

    GlassCard(
        onClick = onClick,
        onLongClick = onLongClick,
        onClickLabel = item.title,
        modifier = modifier,
        shape = shape,
    ) {
        BlurredCover(item.imageUrl, ui = ui, disableBlur = disableBlur, allowLiveBlur = false)
        Column(Modifier.padding(9.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                HomeArtwork(item, ui, artShape, Modifier.fillMaxSize())
                if (large && item.kind != MusicKind.Artist) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            GlassCardTexts(
                item = item,
                centered = round,
                modifier = Modifier.padding(start = 5.dp, end = 5.dp, top = 9.dp, bottom = 3.dp),
            )
        }
    }
}

/** Liquid Glass single-line row card for tracks, local files, or list-style shelves. */
@Composable
internal fun ShelfListRow(
    item: Music,
    ui: PlayerViewModel,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    disableBlur: Boolean = false,
) {
    GlassCard(
        onClick = onClick,
        onLongClick = onLongClick,
        onClickLabel = item.title,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
    ) {
        BlurredCover(item.imageUrl, ui = ui, disableBlur = disableBlur, allowLiveBlur = false)
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeArtwork(
                item = item,
                ui = ui,
                shape = if (item.kind == MusicKind.Artist) CircleShape else RoundedCornerShape(14.dp),
                modifier = Modifier.size(52.dp),
                compactTarget = true,
            )
            GlassCardTexts(item, centered = false, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        }
    }
}

/** Responsive layout renderer for user-configured Home shelves. */
@Composable
internal fun ShelfItems(
    items: List<Music>,
    style: ShelfStyle,
    ui: PlayerViewModel,
    onClick: (Music) -> Unit,
    onLongClick: (Music) -> Unit,
    disableBlur: Boolean = false,
    columns: Int = 2,
    pill: @Composable (Music, Modifier) -> Unit,
) {
    val safeCols = columns.coerceAtLeast(1)
    when (style) {
        ShelfStyle.CAROUSEL, ShelfStyle.LARGE -> {
            val isLarge = style == ShelfStyle.LARGE
            val width: Dp = if (isLarge) 216.dp else 156.dp
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = Music::id, contentType = { it.kind }) { item ->
                    ShelfCoverCard(
                        item = item,
                        ui = ui,
                        modifier = Modifier.width(width),
                        onClick = { onClick(item) },
                        onLongClick = { onLongClick(item) },
                        disableBlur = disableBlur,
                        large = isLarge,
                    )
                }
            }
        }
        ShelfStyle.GRID -> Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items.chunked(safeCols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { item ->
                        ShelfCoverCard(
                            item = item,
                            ui = ui,
                            modifier = Modifier.weight(1f),
                            onClick = { onClick(item) },
                            onLongClick = { onLongClick(item) },
                            disableBlur = disableBlur,
                        )
                    }
                    repeat(safeCols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        ShelfStyle.LIST -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items.forEach { item ->
                ShelfListRow(item, ui, { onClick(item) }, { onLongClick(item) }, disableBlur = disableBlur)
            }
        }
        else -> Column(
            Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            items.chunked(safeCols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    row.forEach { item -> pill(item, Modifier.weight(1f)) }
                    repeat(safeCols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
