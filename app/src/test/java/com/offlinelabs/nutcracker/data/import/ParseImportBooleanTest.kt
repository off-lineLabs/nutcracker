package com.offlinelabs.nutcracker.data.import

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParseImportBooleanTest {

    @Test
    fun acceptsTrueFalseOneZeroYesNoInAnyCase() {
        listOf("true", "TRUE", "True", "1", "yes", "YES", " true ").forEach { assertEquals(it, true, parseImportBoolean(it)) }
        listOf("false", "FALSE", "False", "0", "no", "No", " false ").forEach { assertEquals(it, false, parseImportBoolean(it)) }
    }

    @Test
    fun blankOrUnknownIsNull() {
        listOf(null, "", "  ", "maybe", "2").forEach { assertNull(it, parseImportBoolean(it)) }
    }
}
