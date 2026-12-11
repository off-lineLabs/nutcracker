package com.offlinelabs.nutcracker.util

import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultPillNameTest {
    private val known = listOf("Supplement", "Suplemento")

    @Test
    fun originalDefault_followsCurrentLanguage() {
        assertEquals("Suplemento", localizeDefaultName("Supplement", known, "Suplemento"))
        assertEquals("Supplement", localizeDefaultName("Suplemento", known, "Supplement"))
    }

    @Test
    fun userNames_areKept() {
        assertEquals("Vitamin D", localizeDefaultName("Vitamin D", known, "Suplemento"))
    }
}
