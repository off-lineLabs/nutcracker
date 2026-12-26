package com.offlinelabs.nutcracker.data.model

import com.google.gson.Gson
import com.offlinelabs.nutcracker.data.AppLanguage
import com.offlinelabs.nutcracker.data.mapper.FoodInfoMapper
import com.offlinelabs.nutcracker.data.service.SearchPage
import com.offlinelabs.nutcracker.data.service.mergeSearchPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Open Food Facts sends "" for names and ingredients nobody translated. */
@RunWith(RobolectricTestRunner::class)
class ProductNameTest {
    private fun product(json: String) = Gson().fromJson(json, Product::class.java)

    @Test fun emptyTranslation_fallsBackToTheNextFilledName() {
        val milk = product("""{"product_name":"Leche entera","product_name_en":"","product_name_es":" ","product_name_pt":""}""")
        AppLanguage.entries.forEach { assertEquals("Leche entera", milk.getLocalizedProductName(it)) }
        val info = FoodInfoMapper.mapToFoodInfo(OpenFoodFactsResponse(status = 1, statusVerbose = "found", product = milk), AppLanguage.ENGLISH)
        assertEquals("Leche entera", info?.name)
    }

    @Test fun filledTranslation_isStillPreferred() {
        val milk = product("""{"product_name":"Leche","product_name_en":"Milk","product_name_pt":"Leite"}""")
        assertEquals("Leite", milk.getLocalizedProductName(AppLanguage.PORTUGUESE))
        assertEquals("Milk", milk.getLocalizedProductName(AppLanguage.SPANISH))
    }

    @Test fun onlyAnotherLanguage_isUsedRatherThanUnknown() {
        val milk = product("""{"product_name":"","product_name_es":"Leche"}""")
        assertTrue(milk.hasName())
        assertEquals("Leche", milk.getLocalizedProductName(AppLanguage.ENGLISH))
        assertFalse(product("""{"product_name":"","product_name_en":" "}""").hasName())
    }

    @Test fun emptyIngredients_fallBackToo() {
        val milk = product("""{"ingredients_text":"Leche","ingredients_text_en":""}""")
        assertEquals("Leche", milk.getLocalizedIngredientsText(AppLanguage.ENGLISH))
    }

    @Test fun mergingPages_doesNotTreatEmptyNamesAsTheSameFood() {
        val pages = listOf("Leche", "Leite").map { SearchPage(listOf(product("""{"product_name":"","product_name_es":"$it"}""")), true) }
        assertEquals(2, mergeSearchPages(pages).size)
    }
}
