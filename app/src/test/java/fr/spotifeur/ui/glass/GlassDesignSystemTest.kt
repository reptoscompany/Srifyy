package fr.spotifeur.ui.glass

import android.os.Build
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassDesignSystemTest {
    @Test
    fun blurDisabledBelowApi31AndFallsBackToZeroRadius() {
        val legacyCaps = GlassCapabilities(
            disableBlurPreference = false,
            sdkInt = Build.VERSION_CODES.R,
        )
        assertFalse(legacyCaps.apiSupportsBlur)
        assertFalse(legacyCaps.blurEnabled)
        assertEquals(0.dp, legacyCaps.resolveBlurRadius(36.dp))
    }

    @Test
    fun blurEnabledOnApi31PlusUnlessPreferenceDisablesIt() {
        val enabledCaps = GlassCapabilities(
            disableBlurPreference = false,
            sdkInt = Build.VERSION_CODES.S,
        )
        assertTrue(enabledCaps.apiSupportsBlur)
        assertTrue(enabledCaps.blurEnabled)
        assertEquals(36.dp, enabledCaps.resolveBlurRadius(36.dp))

        val disabledByPref = GlassCapabilities(
            disableBlurPreference = true,
            sdkInt = Build.VERSION_CODES.S,
        )
        assertTrue(disabledByPref.apiSupportsBlur)
        assertFalse(disabledByPref.blurEnabled)
        assertEquals(0.dp, disabledByPref.resolveBlurRadius(36.dp))
    }

    @Test
    fun nonBlurFallbackFillsAreMoreOpaqueThanTranslucentBlurFills() {
        for (tier in GlassTier.entries) {
            val blurFill = GlassTokens.fillFor(tier, blurEnabled = true)
            val fallbackFill = GlassTokens.fillFor(tier, blurEnabled = false)
            assertNotEquals(blurFill, fallbackFill)
            assertTrue(
                "Expected higher alpha fallback for $tier",
                fallbackFill.alpha > blurFill.alpha,
            )
        }
    }
}
