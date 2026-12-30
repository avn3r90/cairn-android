package com.cairn.meshcore

import com.cairn.meshcore.ui.components.isValidNodeNameUtf8
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewCompanionWizardTest {

    @Test
    fun validatesNodeNameByUtf8Bytes() {
        assertFalse(isValidNodeNameUtf8(""))
        assertFalse(isValidNodeNameUtf8("   "))
        assertTrue(isValidNodeNameUtf8("cairn-node-01"))
        assertTrue(isValidNodeNameUtf8("a".repeat(31)))
        assertFalse(isValidNodeNameUtf8("a".repeat(32)))
        // Each 'ł' is 2 bytes in UTF-8: 15 * 2 = 30 <= 31 (valid), 16 * 2 = 32 > 31 (invalid)
        assertTrue(isValidNodeNameUtf8("ł".repeat(15)))
        assertFalse(isValidNodeNameUtf8("ł".repeat(16)))
    }
}
