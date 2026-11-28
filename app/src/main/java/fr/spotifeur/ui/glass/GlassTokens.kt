package fr.spotifeur.ui.glass

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.spotifeur.ui.theme.BrandPurpleDark
import fr.spotifeur.ui.theme.BrandPurplePrimary
import fr.spotifeur.ui.theme.GoogleSansRounded
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

enum class GlassTier {
    Subtle,
    Standard,
    Elevated,
    Accent,
    Pill,
}

/**
 * Centralized Apple-inspired Liquid Glass design tokens using SRIFYY's obsidian & violet palette.
 */
object GlassTokens {
    // Obsidian & charcoal backgrounds
    val CanvasBlack = Color(0xFF000000)
    val CanvasObsidian = Color(0xFF08070C)
    val CharcoalDeep = Color(0xFF0F0D16)
    val CharcoalElevated = Color(0xFF15131E)
    val CharcoalSurface = Color(0xFF1B1827)
    val ArtworkFallbackBg = Color(0xFF181523)
    val OverlayScrim = Color(0xFF030208).copy(alpha = 0.68f)

    // SRIFYY brand violet palette
    val VioletPrimary = BrandPurplePrimary
    val VioletDark = BrandPurpleDark
    val VioletAccent = Color(0xFFA87BFF)
    val VioletGlow = Color(0xFF7B4DFF)
    val VioletDeep = Color(0xFF31175B)
    val VioletHighlight = Color(0xFFD6B8FF)
    val AuraPrimary = Color(0xFF4C2286)
    val AuraSecondary = Color(0xFF33185E)

    // Translucent glass fills (used when blur is available)
    val FillSubtle = CharcoalElevated.copy(alpha = 0.48f)
    val FillStandard = CharcoalElevated.copy(alpha = 0.62f)
    val FillElevated = Color(0xFF15121F).copy(alpha = 0.88f)
    val FillPill = Color(0xFF191624).copy(alpha = 0.68f)
    val FillAccent = VioletDeep.copy(alpha = 0.62f)
    val FillSheet = Color(0xFF12101B).copy(alpha = 0.90f)
    val FillDialog = Color(0xFF14111E).copy(alpha = 0.92f)
    val FillError = Color(0xFF4A1622).copy(alpha = 0.56f)

    // Higher-opacity charcoal fallback fills (API 26-30 or when disableBlurAllOver is enabled)
    val FillSubtleFallback = Color(0xFF14121D).copy(alpha = 0.86f)
    val FillStandardFallback = Color(0xFF171522).copy(alpha = 0.91f)
    val FillElevatedFallback = Color(0xFF171422).copy(alpha = 0.96f)
    val FillPillFallback = Color(0xFF1B1828).copy(alpha = 0.92f)
    val FillAccentFallback = Color(0xFF281548).copy(alpha = 0.92f)
    val FillSheetFallback = Color(0xFF13111C).copy(alpha = 0.98f)
    val FillDialogFallback = Color(0xFF151220).copy(alpha = 0.98f)
    val FillErrorFallback = Color(0xFF3A121C).copy(alpha = 0.90f)

    // Text contrast hierarchy
    val TextPrimary = Color(0xFFF6F4FF)
    val TextSecondary = Color(0xFFB7B1CC)
    val TextMuted = Color(0xFF8C85A3)
    val TextOnAccent = Color(0xFF0F0B1A)
    val TextError = Color(0xFFFFB4C2)
    val TitleShadow = Shadow(Color.Black.copy(alpha = 0.45f), blurRadius = 10f)

    // Specular borders
    val SpecularBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.24f),
            VioletAccent.copy(alpha = 0.16f),
            Color.White.copy(alpha = 0.05f),
        )
    )

    val SubtleBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.15f),
            Color.White.copy(alpha = 0.04f),
        )
    )

    val VioletBorderBrush = Brush.linearGradient(
        colors = listOf(
            VioletAccent.copy(alpha = 0.55f),
            Color.White.copy(alpha = 0.14f),
        )
    )

    val SpotlightBorderBrush = Brush.linearGradient(
        colors = listOf(
            VioletAccent.copy(alpha = 0.42f),
            Color.White.copy(alpha = 0.20f),
            Color.White.copy(alpha = 0.06f),
        )
    )

    val ErrorBorderBrush = Brush.linearGradient(
        colors = listOf(
            TextError.copy(alpha = 0.48f),
            Color.White.copy(alpha = 0.08f),
        )
    )

    // Delicate vertical light reflection sheen across glass panels
    val SpecularSheenBrush = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = 0.11f),
        0.35f to Color.White.copy(alpha = 0.025f),
        1.0f to Color.Black.copy(alpha = 0.16f),
    )

    val PrimaryButtonBrush = Brush.linearGradient(
        colors = listOf(Color.White, Color(0xFFE7DAFF)),
    )

    val DestructiveButtonBrush = Brush.linearGradient(
        colors = listOf(FillErrorFallback, FillErrorFallback),
    )

    val LikedArtworkBrush = Brush.linearGradient(
        colors = listOf(VioletDeep, VioletGlow.copy(alpha = 0.72f)),
    )

    val ArtFallbackBrush = Brush.linearGradient(
        colors = listOf(VioletDeep.copy(alpha = 0.65f), Color(0xFF100E18)),
    )

    val BlurredCoverVeil = Brush.verticalGradient(
        0f to Color(0xFF0A090F).copy(alpha = 0.25f),
        1f to CanvasObsidian.copy(alpha = 0.76f),
    )

    fun fillFor(tier: GlassTier, blurEnabled: Boolean): Color = when (tier) {
        GlassTier.Subtle -> if (blurEnabled) FillSubtle else FillSubtleFallback
        GlassTier.Standard -> if (blurEnabled) FillStandard else FillStandardFallback
        GlassTier.Elevated -> if (blurEnabled) FillElevated else FillElevatedFallback
        GlassTier.Accent -> if (blurEnabled) FillAccent else FillAccentFallback
        GlassTier.Pill -> if (blurEnabled) FillPill else FillPillFallback
    }

    fun borderFor(tier: GlassTier): Brush = when (tier) {
        GlassTier.Subtle -> SubtleBorderBrush
        GlassTier.Accent -> VioletBorderBrush
        GlassTier.Standard, GlassTier.Elevated, GlassTier.Pill -> SpecularBorderBrush
    }
}

private fun smoothSquircle(radius: Dp): Shape = AbsoluteSmoothCornerShape(
    cornerRadiusTL = radius,
    cornerRadiusTR = radius,
    cornerRadiusBL = radius,
    cornerRadiusBR = radius,
    smoothnessAsPercentTL = 60,
    smoothnessAsPercentTR = 60,
    smoothnessAsPercentBL = 60,
    smoothnessAsPercentBR = 60,
)

/**
 * Standardized smooth corner shapes matching SRIFYY's squircle geometry.
 */
@Immutable
object GlassShapes {
    val xs: Shape = smoothSquircle(12.dp)
    val sm: Shape = smoothSquircle(16.dp)
    val md: Shape = smoothSquircle(22.dp)
    val lg: Shape = smoothSquircle(26.dp)
    val xl: Shape = smoothSquircle(28.dp)
    val pill: Shape = CircleShape
    val sheetTop: Shape = AbsoluteSmoothCornerShape(
        cornerRadiusTL = 28.dp,
        cornerRadiusTR = 28.dp,
        cornerRadiusBL = 0.dp,
        cornerRadiusBR = 0.dp,
        smoothnessAsPercentTL = 60,
        smoothnessAsPercentTR = 60,
        smoothnessAsPercentBL = 0,
        smoothnessAsPercentBR = 0,
    )
}

/**
 * Consistent spacing scale across Liquid Glass layouts.
 */
@Immutable
object GlassSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val gutterCompact = 16.dp
    val gutterExpanded = 22.dp
}

/**
 * Shared typography scale anchored on [GoogleSansRounded] with Liquid Glass contrast colors.
 */
@Immutable
object GlassTypography {
    val displayGreeting = TextStyle(
        fontFamily = GoogleSansRounded,
        fontWeight = FontWeight.Bold,
        fontSize = 31.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
        color = GlassTokens.TextPrimary,
    )

    val sectionTitle = TextStyle(
        fontFamily = GoogleSansRounded,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
        color = GlassTokens.TextPrimary,
    )

    val sheetTitle = TextStyle(
        fontFamily = GoogleSansRounded,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = GlassTokens.TextPrimary,
    )

    val cardTitle = TextStyle(
        fontFamily = GoogleSansRounded,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.5.sp,
        lineHeight = 18.sp,
        shadow = GlassTokens.TitleShadow,
        color = GlassTokens.TextPrimary,
    )

    val cardSubtitle = TextStyle(
        fontFamily = GoogleSansRounded,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = GlassTokens.TextSecondary,
    )

    val body = TextStyle(
        fontFamily = GoogleSansRounded,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = GlassTokens.TextSecondary,
    )

    val buttonLabel = TextStyle(
        fontFamily = GoogleSansRounded,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    )

    val chipLabel = TextStyle(
        fontFamily = GoogleSansRounded,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        color = GlassTokens.TextPrimary,
    )
}
