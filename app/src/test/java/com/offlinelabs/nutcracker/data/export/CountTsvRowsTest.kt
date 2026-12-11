package com.offlinelabs.nutcracker.data.export

import org.junit.Assert.assertEquals
import org.junit.Test

class CountTsvRowsTest {
    @Test fun headerOnly_isZero() = assertEquals(0, countTsvRows("id\tname\n"))
    @Test fun empty_isZero() = assertEquals(0, countTsvRows(""))
    @Test fun countsDataRows() = assertEquals(2, countTsvRows("id\tname\n1\ta\n2\tb\n\n"))
}
