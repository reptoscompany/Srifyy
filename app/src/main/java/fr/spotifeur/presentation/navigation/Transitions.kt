package fr.spotifeur.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import fr.spotifeur.ui.glass.GlassMotionConfig
import fr.spotifeur.ui.glass.GlassMotionDurations
import fr.spotifeur.ui.glass.GlassMotionEasing
import kotlin.math.roundToInt

/**
 * Forward push transition for nested destinations: subtle directional horizontal slide paired
 * with a clean opacity reveal using centralized [GlassMotionDurations] and [GlassMotionEasing].
 */
internal fun glassForwardEnter(motion: GlassMotionConfig = GlassMotionConfig()): EnterTransition {
    if (motion.reducedMotion) return EnterTransition.None
    return slideInHorizontally(
        initialOffsetX = { (it * 0.10f).roundToInt() },
        animationSpec = tween(
            durationMillis = GlassMotionDurations.Standard,
            easing = GlassMotionEasing.Decelerate,
        ),
    ) + fadeIn(
        animationSpec = tween(
            durationMillis = GlassMotionDurations.Fast,
            easing = GlassMotionEasing.Standard,
        ),
    )
}

/**
 * Receding exit for the previous screen during forward push navigation.
 */
internal fun glassForwardExit(motion: GlassMotionConfig = GlassMotionConfig()): ExitTransition {
    if (motion.reducedMotion) return ExitTransition.None
    return slideOutHorizontally(
        targetOffsetX = { -(it * 0.06f).roundToInt() },
        animationSpec = tween(
            durationMillis = GlassMotionDurations.Standard,
            easing = GlassMotionEasing.Standard,
        ),
    ) + fadeOut(
        animationSpec = tween(
            durationMillis = GlassMotionDurations.VeryFast,
            easing = GlassMotionEasing.Accelerate,
        ),
    )
}

/**
 * Pop-back reveal for the returning screen: mirrors the forward recede smoothly without zoom jumps.
 */
internal fun glassBackEnter(motion: GlassMotionConfig = GlassMotionConfig()): EnterTransition {
    if (motion.reducedMotion) return EnterTransition.None
    return slideInHorizontally(
        initialOffsetX = { -(it * 0.06f).roundToInt() },
        animationSpec = tween(
            durationMillis = GlassMotionDurations.Standard,
            easing = GlassMotionEasing.Decelerate,
        ),
    ) + fadeIn(
        animationSpec = tween(
            durationMillis = GlassMotionDurations.Fast,
            easing = GlassMotionEasing.Standard,
        ),
    )
}

/**
 * Pop-back exit for nested screens: slides gently to the right and fades out cleanly.
 */
internal fun glassBackExit(motion: GlassMotionConfig = GlassMotionConfig()): ExitTransition {
    if (motion.reducedMotion) return ExitTransition.None
    return slideOutHorizontally(
        targetOffsetX = { (it * 0.12f).roundToInt() },
        animationSpec = tween(
            durationMillis = GlassMotionDurations.Standard,
            easing = GlassMotionEasing.Accelerate,
        ),
    ) + fadeOut(
        animationSpec = tween(
            durationMillis = GlassMotionDurations.VeryFast,
            easing = GlassMotionEasing.Accelerate,
        ),
    )
}

/**
 * Top-level tab switch entrance: crisp, responsive fade avoiding full-screen offscreen layer scaling.
 */
internal fun glassTabEnter(motion: GlassMotionConfig = GlassMotionConfig()): EnterTransition {
    if (motion.reducedMotion) return EnterTransition.None
    return fadeIn(
        animationSpec = tween(
            durationMillis = GlassMotionDurations.Standard,
            easing = GlassMotionEasing.Decelerate,
        ),
    )
}

/**
 * Top-level tab switch exit: quick, restrained fade-out.
 */
internal fun glassTabExit(motion: GlassMotionConfig = GlassMotionConfig()): ExitTransition {
    if (motion.reducedMotion) return ExitTransition.None
    return fadeOut(
        animationSpec = tween(
            durationMillis = GlassMotionDurations.Fast,
            easing = GlassMotionEasing.Accelerate,
        ),
    )
}
