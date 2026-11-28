package fr.spotifeur.ui.glass

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.TweenSpec
import fr.spotifeur.presentation.navigation.Screen
import fr.spotifeur.presentation.navigation.glassBackEnter
import fr.spotifeur.presentation.navigation.glassBackExit
import fr.spotifeur.presentation.navigation.glassForwardEnter
import fr.spotifeur.presentation.navigation.glassForwardExit
import fr.spotifeur.presentation.navigation.glassTabEnter
import fr.spotifeur.presentation.navigation.glassTabExit
import fr.spotifeur.presentation.navigation.isTopLevelTabSwitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassMotionTest {

    @Test
    fun motionDurationTiersFollowMonotonicOrder() {
        assertTrue(GlassMotionDurations.Instant < GlassMotionDurations.VeryFast)
        assertTrue(GlassMotionDurations.VeryFast < GlassMotionDurations.Fast)
        assertTrue(GlassMotionDurations.Fast < GlassMotionDurations.Standard)
        assertTrue(GlassMotionDurations.Standard < GlassMotionDurations.Smooth)
        assertTrue(GlassMotionDurations.Smooth < GlassMotionDurations.Slow)
    }

    @Test
    fun motionSpringsAreCriticallyDampedAndSubtleWithoutExcessiveBounce() {
        assertTrue(GlassMotionSprings.SnappyDamping in 0.75f..1.0f)
        assertTrue(GlassMotionSprings.StandardDamping in 0.75f..1.0f)
        assertTrue(GlassMotionSprings.SmoothDamping in 0.75f..1.0f)
        assertTrue(GlassMotionSprings.ExpressiveDamping in 0.75f..1.0f)

        assertTrue(GlassMotionSprings.SnappyStiffness > GlassMotionSprings.StandardStiffness)
        assertTrue(GlassMotionSprings.StandardStiffness > GlassMotionSprings.SmoothStiffness)
        assertTrue(GlassMotionSprings.SmoothStiffness > GlassMotionSprings.ExpressiveStiffness)
    }

    @Test
    fun easingCurvesStartAtZeroAndSettleAtOne() {
        listOf(
            GlassMotionEasing.Standard,
            GlassMotionEasing.Decelerate,
            GlassMotionEasing.Accelerate,
            GlassMotionEasing.Subtle,
            GlassMotionEasing.Linear,
        ).forEach { easing ->
            assertEquals(0f, easing.transform(0f), 0.001f)
            assertEquals(1f, easing.transform(1f), 0.001f)
            val mid = easing.transform(0.5f)
            assertTrue(mid in 0f..1f)
        }
    }

    @Test
    fun reducedMotionScaleDetectionAndConfigSnapBehavior() {
        assertFalse(isReducedMotionScale(1f))
        assertFalse(isReducedMotionScale(0.5f))
        assertTrue(isReducedMotionScale(0f))
        assertTrue(isReducedMotionScale(-1f))
        assertTrue(isReducedMotionScale(Float.NaN))

        val normal = GlassMotionConfig(reducedMotion = false)
        assertEquals(240, normal.duration(240))
        assertEquals(GlassMotionSpecs.PressScaleTarget, normal.pressScaleTarget(true), 0.0001f)
        assertEquals(1f, normal.pressScaleTarget(false), 0.0001f)
        assertTrue(normal.spec(GlassMotionSpecs.StandardFloat) is TweenSpec)

        val reduced = GlassMotionConfig(reducedMotion = true)
        assertEquals(0, reduced.duration(240))
        assertEquals(1f, reduced.pressScaleTarget(true), 0.0001f)
        assertTrue(reduced.spec(GlassMotionSpecs.StandardFloat) is SnapSpec)
        assertTrue(reduced.transitionTween<Float>(GlassMotionDurations.Smooth) is SnapSpec)
    }

    @Test
    fun navigationTransitionsRespectReducedMotionAndTopLevelRouteClassification() {
        val normal = GlassMotionConfig(reducedMotion = false)
        val reduced = GlassMotionConfig(reducedMotion = true)

        assertTrue(glassForwardEnter(normal) != EnterTransition.None)
        assertTrue(glassForwardExit(normal) != ExitTransition.None)
        assertTrue(glassBackEnter(normal) != EnterTransition.None)
        assertTrue(glassBackExit(normal) != ExitTransition.None)
        assertTrue(glassTabEnter(normal) != EnterTransition.None)
        assertTrue(glassTabExit(normal) != ExitTransition.None)

        assertEquals(EnterTransition.None, glassForwardEnter(reduced))
        assertEquals(ExitTransition.None, glassForwardExit(reduced))
        assertEquals(EnterTransition.None, glassBackEnter(reduced))
        assertEquals(ExitTransition.None, glassBackExit(reduced))
        assertEquals(EnterTransition.None, glassTabEnter(reduced))
        assertEquals(ExitTransition.None, glassTabExit(reduced))

        assertTrue(isTopLevelTabSwitch(Screen.Home.route, Screen.Search.route))
        assertTrue(isTopLevelTabSwitch(Screen.Search.route, Screen.Library.route))
        assertFalse(isTopLevelTabSwitch(Screen.Home.route, Screen.Home.route))
        assertFalse(isTopLevelTabSwitch(Screen.Home.route, Screen.Settings.route))
        assertFalse(isTopLevelTabSwitch(Screen.Settings.route, Screen.SettingsCategory.route))
        assertFalse(isTopLevelTabSwitch(null, Screen.Home.route))
    }
}
