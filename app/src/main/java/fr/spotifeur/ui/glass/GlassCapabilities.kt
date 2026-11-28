package fr.spotifeur.ui.glass

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Centralized capability state for Liquid Glass blur rendering across SRIFYY.
 *
 * - On Android 12+ (API 31+) with [disableBlurPreference] disabled, real RenderEffect/Compose blur
 *   is permitted on bounded decorative layers.
 * - On API 26–30 or when the user enables "Disable blur everywhere", [blurEnabled] returns `false`
 *   so glass surfaces automatically switch to higher-opacity charcoal fallback fills.
 */
@Immutable
data class GlassCapabilities(
    val disableBlurPreference: Boolean = false,
    val sdkInt: Int = Build.VERSION.SDK_INT,
) {
    val apiSupportsBlur: Boolean
        get() = sdkInt >= Build.VERSION_CODES.S

    val blurEnabled: Boolean
        get() = apiSupportsBlur && !disableBlurPreference

    fun resolveBlurRadius(requested: Dp): Dp =
        if (blurEnabled && requested > 0.dp) requested else 0.dp
}

val LocalGlassCapabilities = staticCompositionLocalOf { GlassCapabilities() }

@Composable
fun rememberGlassBlurEnabled(): Boolean = LocalGlassCapabilities.current.blurEnabled

/**
 * Applies bounded decorative blur only on API 31+ when blur is globally enabled.
 * Do NOT use on repeating items inside large scrolling lists unless intentionally bounded.
 */
@Composable
fun Modifier.glassDecorativeBlur(
    radius: Dp = 36.dp,
    enabled: Boolean = true,
): Modifier {
    val capabilities = LocalGlassCapabilities.current
    val resolved = if (enabled) capabilities.resolveBlurRadius(radius) else 0.dp
    return if (resolved > 0.dp) {
        this.blur(resolved, BlurredEdgeTreatment.Unbounded)
    } else {
        this
    }
}
