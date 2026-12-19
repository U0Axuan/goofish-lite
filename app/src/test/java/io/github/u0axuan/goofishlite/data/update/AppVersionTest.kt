package io.github.u0axuan.goofishlite.data.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {
    @Test
    fun comparesReleaseNumbers() {
        assertTrue(AppVersion.isNewer("v0.4.0-beta1", "0.3.0-beta1-debug"))
        assertFalse(AppVersion.isNewer("0.3.0-beta1", "0.3.0-beta1-debug"))
    }

    @Test
    fun stableReleaseIsNewerThanItsPrerelease() {
        assertTrue(AppVersion.isNewer("0.4.0", "0.4.0-beta1"))
        assertFalse(AppVersion.isNewer("0.4.0-beta1", "0.4.0"))
    }

    @Test
    fun comparesNumericPrereleaseIdentifiersNumerically() {
        assertTrue(AppVersion.isNewer("0.4.0-beta10", "0.4.0-beta2"))
    }

    @Test
    fun recognizesPublicBetaUpgrade() {
        assertTrue(AppVersion.isNewer("0.5.0-beta1", "0.4.0-beta1"))
        assertFalse(AppVersion.isNewer("0.4.0-beta1", "0.5.0-beta1"))
    }

    @Test
    fun stableChannelAndBetaMigration() {
        assertTrue(AppVersion.isEligibleUpdate("0.5.3", "0.5.3-beta1", false))
        assertTrue(AppVersion.isEligibleUpdate("0.5.4", "0.5.3", false))
        assertFalse(AppVersion.isEligibleUpdate("0.5.4-beta1", "0.5.3", true))
        assertFalse(AppVersion.isEligibleUpdate("0.5.4-beta1", "0.5.3", false))
        assertFalse(AppVersion.isEligibleUpdate("0.5.4", "0.5.3", true))
        assertFalse(AppVersion.isEligibleUpdate("0.5.3", "0.5.3", false))
        assertTrue(AppVersion.isEligibleUpdate("0.5.4-beta1", "0.5.3-beta1", true))
    }
}
