package com.offlinelabs.nutcracker.data

import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class HiddenFoodsTest {
    private fun meal(
        id: Long,
        name: String,
        brand: String? = null,
        notes: String? = null,
        visible: Boolean = false
    ) = Meal(
        id = id, name = name, brand = brand, calories = 100, carbohydrates_g = 0.0, protein_g = 0.0,
        fat_g = 0.0, fiber_g = 0.0, sodium_mg = 0.0, servingSize_value = 100.0,
        servingSize_unit = ServingSizeUnit.GRAMS, notes = notes, isVisible = visible
    )

    private fun ids(list: List<Meal>) = list.map { it.id }

    @Test
    fun `snapshots from check-ins are excluded`() {
        val result = hiddenFoodsToShow(listOf(meal(1, "Stew"), meal(2, "Apple")), emptyList(), setOf(1L))
        assertEquals(listOf(2L), ids(result))
    }

    @Test
    fun `snapshots with a recipe note are excluded`() {
        val result = hiddenFoodsToShow(listOf(meal(1, "Stew", notes = "recipe:7"), meal(2, "Apple")), emptyList(), emptySet())
        assertEquals(listOf(2L), ids(result))
    }

    @Test
    fun `ordinary notes do not exclude`() {
        val result = hiddenFoodsToShow(listOf(meal(1, "Stew", notes = "my recipe: good")), emptyList(), emptySet())
        assertEquals(listOf(1L), ids(result))
    }

    @Test
    fun `hidden duplicates of a visible food are excluded`() {
        val visible = listOf(meal(10, "Apple", visible = true))
        val result = hiddenFoodsToShow(listOf(meal(1, "  APPLE "), meal(2, "Pear")), visible, emptySet())
        assertEquals(listOf(2L), ids(result))
    }

    @Test
    fun `same name with another brand is kept`() {
        val visible = listOf(meal(10, "Yogurt", brand = "A", visible = true))
        val result = hiddenFoodsToShow(listOf(meal(1, "Yogurt", brand = "B")), visible, emptySet())
        assertEquals(listOf(1L), ids(result))
    }

    @Test
    fun `duplicates merge into the newest`() {
        val result = hiddenFoodsToShow(
            listOf(meal(3, "Apple", brand = " Farm "), meal(9, "apple ", brand = "farm"), meal(5, "APPLE", brand = "FARM")),
            emptyList(), emptySet()
        )
        assertEquals(listOf(9L), ids(result))
    }

    @Test
    fun `blank and null brand are the same`() {
        val result = hiddenFoodsToShow(listOf(meal(1, "Rice", brand = null), meal(2, "Rice", brand = " ")), emptyList(), emptySet())
        assertEquals(listOf(2L), ids(result))
    }

    @Test
    fun `sorted by name ignoring case`() {
        val result = hiddenFoodsToShow(listOf(meal(1, "banana"), meal(2, "Apple"), meal(3, "Cherry")), emptyList(), emptySet())
        assertEquals(listOf(2L, 1L, 3L), ids(result))
    }
}
