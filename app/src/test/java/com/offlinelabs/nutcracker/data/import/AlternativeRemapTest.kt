package com.offlinelabs.nutcracker.data.import

import org.junit.Assert.assertEquals
import org.junit.Test

class AlternativeRemapTest {
    @Test fun remapsMappedLinks_dropsUnmappedAndSelf() {
        val idMap = mapOf("1" to 101L, "2" to 102L)
        val pending = listOf(101L to 2L, 102L to 1L, 103L to 9L, 104L to 1L, 101L to 1L)
        // 101 -> old 2 (102); 102 -> old 1 (101); 103 unmapped; 104 -> 101; last entry would be self
        val result = remapAlternativeLinks(pending.dropLast(1), idMap)
        assertEquals(mapOf(101L to 102L, 102L to 101L, 104L to 101L), result)
        assertEquals(emptyMap<Long, Long>(), remapAlternativeLinks(listOf(101L to 1L), idMap))
    }
}
