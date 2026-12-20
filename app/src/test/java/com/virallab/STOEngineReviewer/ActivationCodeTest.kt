package com.virallab.STOEngineReviewer

import com.virallab.STOEngineReviewer.domain.ActivationCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivationCodeTest {

    @Test
    fun `normalizes case and surrounding spaces`() {
        assertEquals("K7QM-3XPR-W9TD", ActivationCode.normalize("  k7qm-3xpr-w9td  "))
    }

    @Test
    fun `accepts the prefix-less XXXX-XXXX-XXXX code format`() {
        assertTrue(ActivationCode.isValid("K7QM-3XPR-W9TD"))
        assertTrue(ActivationCode.isValid("ABCD-EFGH-JKLM"))
        assertTrue(ActivationCode.isValid("2345-6789-BCDF"))
    }

    @Test
    fun `rejects malformed codes and old STCW-prefixed codes`() {
        // Old template format must NOT be accepted
        assertFalse(ActivationCode.isValid("STCW-AB12-CD34"))
        assertFalse(ActivationCode.isValid("stcw-depl-oy03"))

        // Wrong shape
        assertFalse(ActivationCode.isValid("K7QM-3XPR"))
        assertFalse(ActivationCode.isValid("K7QM-3XPR-W9TD-ABCD"))
        assertFalse(ActivationCode.isValid("K7QM3XPRW9TD"))

        // Ambiguous characters (I, O, 0, 1) are not allowed
        assertFalse(ActivationCode.isValid("I7QM-3XPR-W9TD"))
        assertFalse(ActivationCode.isValid("O7QM-3XPR-W9TD"))
        assertFalse(ActivationCode.isValid("07QM-3XPR-W9TD"))
        assertFalse(ActivationCode.isValid("17QM-3XPR-W9TD"))

        // Invalid chars / empty
        assertFalse(ActivationCode.isValid("K7Q!-3XPR-W9TD"))
        assertFalse(ActivationCode.isValid(""))
    }
}
