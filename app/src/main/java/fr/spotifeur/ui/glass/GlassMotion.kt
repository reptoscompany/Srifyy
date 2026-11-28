package fr.spotifeur.ui.glass

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * Standardized duration tiers (in milliseconds at 1.0x animator scale) for SRIFYY's
 * Apple-inspired Liquid Glass motion language.
 */
@Immutable
object GlassMotionDurations {
    const val VeryFast = 110
    const val Fast = 160
    const val Standard = 240
    const val Smooth = 340
    const val Slow = 440
    const val Instant = 0
}

/**
 * Fluid easing curves tuned for translucent glass depth and quick, settle-free responsiveness.
 */
@Immutable
object GlassMotionEasing {
    /** Fast departure, silky settle (matches emphasized glass motion). */
    val Standard: Easing = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)

    /** Smooth exponential deceleration for entering panels, labels, and highlights. */
    val Decelerate: Easing = CubicBezierEasing(0.16f, 0.88f, 0.32f, 1.0f)

    /** Crisp acceleration for dismissing transient chrome or indicators. */
    val Accelerate: Easing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)

    /** Symmetric gentle easing for subtle continuous state blends. */
    val Subtle: Easing = FastOutSlowInEasing

    /** Constant rate for linear progress/time indicators. */
    val Linear: Easing = LinearEasing
}

/**
 * Damped spring parameters designed to feel physical and responsive without garish bouncing.
 */
@Immutable
object GlassMotionSprings {
    const val SnappyDamping = 0.88f
    const val SnappyStiffness = 560f

    const val StandardDamping = 0.86f
    const val StandardStiffness = 400f

    const val SmoothDamping = 0.90f
    const val SmoothStiffness = 280f

    const val ExpressiveDamping = 0.82f
    const val ExpressiveStiffness = 220f

    fun <T> snappy(): SpringSpec<T> = spring(
        dampingRatio = SnappyDamping,
        stiffness = SnappyStiffness,
    )

    fun <T> standard(): SpringSpec<T> = spring(
        dampingRatio = StandardDamping,
        stiffness = StandardStiffness,
    )

    fun <T> smooth(): SpringSpec<T> = spring(
        dampingRatio = SmoothDamping,
        stiffness = SmoothStiffness,
    )

    fun <T> expressive(): SpringSpec<T> = spring(
        dampingRatio = ExpressiveDamping,
        stiffness = ExpressiveStiffness,
    )
}

/**
 * Pre-allocated reusable animation specs so composables never reallocate specs during recomposition.
 */
@Immutable
object GlassMotionSpecs {
    const val PressScaleTarget = 0.972f

    val VeryFastFloat: TweenSpec<Float> = tween(
        durationMillis = GlassMotionDurations.VeryFast,
        easing = GlassMotionEasing.Standard,
    )

    val FastFloat: TweenSpec<Float> = tween(
        durationMillis = GlassMotionDurations.Fast,
        easing = GlassMotionEasing.Standard,
    )

    val StandardFloat: TweenSpec<Float> = tween(
        durationMillis = GlassMotionDurations.Standard,
        easing = GlassMotionEasing.Decelerate,
    )

    val SmoothFloat: TweenSpec<Float> = tween(
        durationMillis = GlassMotionDurations.Smooth,
        easing = GlassMotionEasing.Decelerate,
    )

    val SlowFloat: TweenSpec<Float> = tween(
        durationMillis = GlassMotionDurations.Slow,
        easing = GlassMotionEasing.Decelerate,
    )

    val FastExitFloat: TweenSpec<Float> = tween(
        durationMillis = GlassMotionDurations.VeryFast,
        easing = GlassMotionEasing.Accelerate,
    )

    val FastColor: TweenSpec<Color> = tween(
        durationMillis = GlassMotionDurations.Fast,
        easing = GlassMotionEasing.Standard,
    )

    val StandardColor: TweenSpec<Color> = tween(
        durationMillis = GlassMotionDurations.Standard,
        easing = GlassMotionEasing.Standard,
    )

    val FastDp: TweenSpec<Dp> = tween(
        durationMillis = GlassMotionDurations.Fast,
        easing = GlassMotionEasing.Standard,
    )

    val StandardDp: TweenSpec<Dp> = tween(
        durationMillis = GlassMotionDurations.Standard,
        easing = GlassMotionEasing.Decelerate,
    )

    val SmoothDp: TweenSpec<Dp> = tween(
        durationMillis = GlassMotionDurations.Smooth,
        easing = GlassMotionEasing.Decelerate,
    )

    val SmoothIntOffset: TweenSpec<IntOffset> = tween(
        durationMillis = GlassMotionDurations.Smooth,
        easing = GlassMotionEasing.Standard,
    )

    val PressScale: SpringSpec<Float> = GlassMotionSprings.snappy()
    val StandardSpring: SpringSpec<Float> = GlassMotionSprings.standard()
    val SmoothSpring: SpringSpec<Float> = GlassMotionSprings.smooth()
    val ExpressiveSpring: SpringSpec<Float> = GlassMotionSprings.expressive()
}

/**
 * Global runtime motion configuration respecting system reduced-motion settings (API 26+).
 */
@Immutable
data class GlassMotionConfig(
    val reducedMotion: Boolean = false,
) {
    fun duration(millis: Int): Int =
        if (reducedMotion) GlassMotionDurations.Instant else millis.coerceAtLeast(0)

    fun pressScaleTarget(pressed: Boolean): Float =
        if (pressed && !reducedMotion) GlassMotionSpecs.PressScaleTarget else 1f

    fun <T> spec(normal: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else normal

    fun <T> animationSpec(normal: AnimationSpec<T>): AnimationSpec<T> =
        if (reducedMotion) snap() else normal

    fun <T> transitionTween(
        durationMillis: Int = GlassMotionDurations.Smooth,
        easing: Easing = GlassMotionEasing.Decelerate,
    ): FiniteAnimationSpec<T> =
        if (reducedMotion) snap() else tween(durationMillis = durationMillis, easing = easing)
}

internal fun isReducedMotionScale(animatorDurationScale: Float): Boolean =
    !animatorDurationScale.isFinite() || animatorDurationScale <= 0f

private fun readSystemAnimatorScale(context: Context): Float = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
}.getOrDefault(1f)

val LocalGlassMotion = staticCompositionLocalOf { GlassMotionConfig() }

@Composable
fun rememberGlassMotionConfig(): GlassMotionConfig {
    val context = LocalContext.current
    var reducedMotion by remember(context) {
        mutableStateOf(isReducedMotionScale(readSystemAnimatorScale(context)))
    }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reducedMotion = isReducedMotionScale(readSystemAnimatorScale(context))
            }
        }
        val registered = runCatching {
            resolver.registerContentObserver(uri, false, observer)
            true
        }.getOrDefault(false)
        onDispose {
            if (registered) runCatching { resolver.unregisterContentObserver(observer) }
        }
    }
    return remember(reducedMotion) { GlassMotionConfig(reducedMotion = reducedMotion) }
}
