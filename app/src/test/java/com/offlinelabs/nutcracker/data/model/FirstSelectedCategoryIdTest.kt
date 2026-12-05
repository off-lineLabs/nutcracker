package com.offlinelabs.nutcracker.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirstSelectedCategoryIdTest {
    private val categories = listOf(
        MealCategory(id = 4, name = "Snack", sortOrder = 3),
        MealCategory(id = 1, name = "Breakfast", sortOrder = 0),
        MealCategory(id = 2, name = "Lunch", sortOrder = 1)
    )

    @Test
    fun nothingSelectedGivesNull() {
        assertNull(firstSelectedCategoryId(categories, emptyList()))
    }

    @Test
    fun picksLowestSortOrderNotSelectionOrder() {
        assertEquals(1L, firstSelectedCategoryId(categories, listOf(4L, 1L)))
        assertEquals(2L, firstSelectedCategoryId(categories, listOf(4L, 2L)))
    }

    @Test
    fun unknownIdsAreIgnored() {
        assertNull(firstSelectedCategoryId(categories, listOf(99L)))
        assertEquals(4L, firstSelectedCategoryId(categories, listOf(99L, 4L)))
    }
}
