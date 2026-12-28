package com.example

import com.example.update.AppUpdateManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the current [AppUpdateManager.isRemoteNewer] version comparison logic.
 */
class UpdateRulesTest {

    @Test
    fun numericTupleOrderingBeatsStringOrdering() {
        assertTrue(AppUpdateManager.isRemoteNewer("1.0.10", "1.0.9"))
        assertTrue(AppUpdateManager.isRemoteNewer("1.10.0", "1.9.0"))
        assertTrue(AppUpdateManager.isRemoteNewer("2.0.0", "1.99.99"))
        assertFalse(AppUpdateManager.isRemoteNewer("1.0.9", "1.0.10"))
    }

    @Test
    fun handlesPrefixAndPrereleaseSuffixes() {
        assertTrue(AppUpdateManager.isRemoteNewer("v1.0.45", "1.0.44-test"))
        assertTrue(AppUpdateManager.isRemoteNewer("V1.0.46-beta.1", "v1.0.45"))
        assertFalse(AppUpdateManager.isRemoteNewer("V1.0.45", "1.0.45"))
        assertFalse(AppUpdateManager.isRemoteNewer("v1.0.45-test", "1.0.45"))
    }

    @Test
    fun equalAndDowngradeReturnFalse() {
        assertFalse(AppUpdateManager.isRemoteNewer("1.0.45", "1.0.45"))
        assertFalse(AppUpdateManager.isRemoteNewer("1.0.44", "1.0.45"))
        assertFalse(AppUpdateManager.isRemoteNewer("1.0", "1.0.0"))
    }
}
