package com.example

import com.example.core.VersionUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionUtilsTest {
    @Test
    fun versionComparisonHandlesH10ToH20Scheme() {
        assertTrue(VersionUtils.isNewer("H1.1", "H1.0"))
        assertTrue(VersionUtils.isNewer("H1.10", "H1.2"))
        assertTrue(VersionUtils.isNewer("H1.10", "H1.9"))
        assertTrue(VersionUtils.isNewer("H2.0", "H1.10"))
        assertFalse(VersionUtils.isNewer("H1.0", "H1.0"))
        assertFalse(VersionUtils.isNewer("H1.2", "H1.10"))
    }

    @Test
    fun nextVersionNameFollowsH10ToH20Progression() {
        assertEquals("H1.1", VersionUtils.nextVersionName("H1.0"))
        assertEquals("H1.10", VersionUtils.nextVersionName("H1.9"))
        assertEquals("H2.0", VersionUtils.nextVersionName("H1.10"))
    }
}
