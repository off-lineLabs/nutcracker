package com.offlinelabs.nutcracker.ui.components.supplements

import com.offlinelabs.nutcracker.data.import.ImportValidators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class SupplementLogicTest {

    @Test
    fun columnCount_isAtLeastTwo_andGrowsWithWidth() {
        assertEquals(2, SupplementLogic.columnCount(0f))
        assertEquals(2, SupplementLogic.columnCount(200f))
        assertEquals(2, SupplementLogic.columnCount(251f))
        assertEquals(3, SupplementLogic.columnCount(252f))
        assertEquals(3, SupplementLogic.columnCount(335f))
        assertEquals(4, SupplementLogic.columnCount(336f))
        assertEquals(8, SupplementLogic.columnCount(700f))
    }

    @Test
    fun chunkRows_splitsIntoRows_lastMayBeShorter() {
        val rows = SupplementLogic.chunkRows((1..7).toList(), 3)
        assertEquals(listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7)), rows)
        assertEquals(listOf(listOf(1)), SupplementLogic.chunkRows(listOf(1), 3))
        assertTrue(SupplementLogic.chunkRows(emptyList<Int>(), 3).isEmpty())
        assertEquals(3, SupplementLogic.chunkRows(listOf(1, 2, 3), 0).size)
    }

    @Test
    fun minutes_roundTripAndClamp() {
        assertEquals(8, SupplementLogic.hourOf(485))
        assertEquals(5, SupplementLogic.minuteOf(485))
        assertEquals(485, SupplementLogic.toMinutes(8, 5))
        assertEquals(1439, SupplementLogic.toMinutes(23, 59))
        assertEquals(0, SupplementLogic.clampMinutes(-5))
        assertEquals(1439, SupplementLogic.clampMinutes(5000))
        assertEquals(480, SupplementLogic.DEFAULT_REMINDER_MINUTES)
    }

    @Test
    fun formatMinutes_24And12Hour() {
        assertEquals("08:00", SupplementLogic.formatMinutes(480, true, Locale.US))
        assertEquals("00:00", SupplementLogic.formatMinutes(0, true, Locale.US))
        assertEquals("23:59", SupplementLogic.formatMinutes(1439, true, Locale.US))
        assertEquals("8:00 AM", SupplementLogic.formatMinutes(480, false, Locale.US))
        assertEquals("1:05 PM", SupplementLogic.formatMinutes(13 * 60 + 5, false, Locale.US))
        assertEquals("12:00 AM", SupplementLogic.formatMinutes(0, false, Locale.US))
    }

    @Test
    fun isChanged_detectsAnyField() {
        assertFalse(SupplementLogic.isChanged("Zinc", null, null, " Zinc ", "pill", null))
        assertTrue(SupplementLogic.isChanged("Zinc", null, null, "Zinc 2", null, null))
        assertTrue(SupplementLogic.isChanged("Zinc", null, null, "Zinc", "sun", null))
        assertTrue(SupplementLogic.isChanged("Zinc", "sun", null, "Zinc", "sun", 480))
        assertTrue(SupplementLogic.isChanged("Zinc", "sun", 480, "Zinc", "sun", null))
        assertFalse(SupplementLogic.isChanged("Zinc", "sun", 480, "Zinc", "sun", 480))
    }

    @Test
    fun iconKeys_areUnique_andUnknownFallsBackToDefault() {
        val keys = SupplementIcons.all.map { it.key }
        assertEquals(keys.size, keys.toSet().size)
        assertEquals(14, keys.size)
        assertEquals("pill", SupplementIcons.all.first().key)
        assertEquals("sun", SupplementIcons.forKey("sun").key)
        assertEquals("pill", SupplementIcons.forKey(null).key)
        assertEquals("pill", SupplementIcons.forKey("nope").key)
        assertEquals("pill", SupplementIcons.selectedKey("nope"))
    }

    @Test
    fun import_parsesOptionalColumns_andRejectsBadValues() {
        assertEquals(480, ImportValidators.parseReminderMinutes("480"))
        assertEquals(0, ImportValidators.parseReminderMinutes(" 0 "))
        assertEquals(1439, ImportValidators.parseReminderMinutes("1439"))
        assertNull(ImportValidators.parseReminderMinutes(null))
        assertNull(ImportValidators.parseReminderMinutes(""))
        assertNull(ImportValidators.parseReminderMinutes("abc"))
        assertNull(ImportValidators.parseReminderMinutes("1440"))
        assertNull(ImportValidators.parseReminderMinutes("-1"))
        assertEquals("sun", ImportValidators.parseIconKey(" sun "))
        assertNull(ImportValidators.parseIconKey(""))
        assertNull(ImportValidators.parseIconKey(null))
    }
}
