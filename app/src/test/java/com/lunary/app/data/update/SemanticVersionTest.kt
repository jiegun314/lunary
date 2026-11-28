package com.lunary.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {

    @Test
    fun normalizeStripsLeadingVAndSuffix() {
        assertEquals("0.9.10", SemanticVersion.normalize("v0.9.10"))
        assertEquals("0.9.10", SemanticVersion.normalize("V0.9.10-beta1"))
        assertEquals("1.0.0", SemanticVersion.normalize(" 1.0.0 "))
    }

    @Test
    fun comparesMultiDigitPatchCorrectly() {
        assertTrue(SemanticVersion.isNewer("v0.9.10", "0.9.9"))
        assertTrue(SemanticVersion.isNewer("1.0.0", "0.9.10"))
        assertFalse(SemanticVersion.isNewer("0.9.9", "0.9.10"))
        assertFalse(SemanticVersion.isNewer("v0.9.10", "0.9.10"))
    }
}
