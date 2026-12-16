package com.offlinelabs.nutcracker.data.service

import com.offlinelabs.nutcracker.data.network.OfflineModeException
import com.offlinelabs.nutcracker.data.model.OpenFoodFactsResponse
import com.offlinelabs.nutcracker.data.model.Product
import com.offlinelabs.nutcracker.data.model.SearchResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import com.offlinelabs.nutcracker.util.logger.AppLogger

interface OpenFoodFactsApi {
    @GET("api/v0/product/{barcode}.json")
    suspend fun getProductByBarcode(@Path("barcode") barcode: String): Response<OpenFoodFactsResponse>
    
    @GET("cgi/search.pl")
    suspend fun searchProducts(
        @Query("search_terms") searchTerms: String,
        @Query("search_simple") searchSimple: Int = 1,
        @Query("action") action: String = "process",
        @Query("json") json: Int = 1,
        @Query("page_size") pageSize: Int = 20,
        @Query("lc") languageCode: String? = null,
        @Query("sort_by") sortBy: String? = "popularity",
        @Query("page") page: Int = 1,
        @Query("tagtype_0") tagType: String? = null,
        @Query("tag_contains_0") tagContains: String? = null,
        @Query("tag_0") tagValue: String? = null,
        @Query("fields") fields: String? = null
    ): Response<SearchResponse>
}

class OpenFoodFactsService(private val api: OpenFoodFactsApi) {

    private fun httpError(response: Response<*>): Exception =
        if (response.code() == 404) ProductNotFoundException()
        else OpenFoodFactsHttpException(
            code = response.code(),
            message = "Open Food Facts answered HTTP ${response.code()} ${response.message()}",
            retryAfterSeconds = response.headers()["Retry-After"]?.toLongOrNull()
        )
    
    /**
     * Fetches product information by barcode from Open Food Facts API.
     * The response includes nutrition data in various units, but our mapper
     * prioritizes per-100g/100ml values for consistency and comparability.
     */
    suspend fun getProductByBarcode(barcode: String): Result<OpenFoodFactsResponse> {
        return try {
            val response = api.getProductByBarcode(barcode)
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                if (body.status == 1 && body.product != null) {
                    // Debug logging to see the raw nutriments data
                    body.product.nutriments?.let { nutriments ->
                        AppLogger.d("OpenFoodFactsService", "Raw nutriments data for barcode $barcode:")
                        AppLogger.d("OpenFoodFactsService", "Salt fields: 100g=${nutriments.salt100g}, regular=${nutriments.salt}, value=${nutriments.saltValue}")
                        AppLogger.d("OpenFoodFactsService", "Vitamin C fields: 100g=${nutriments.vitaminC100g}, regular=${nutriments.vitaminC}, value=${nutriments.vitaminCValue}")
                        AppLogger.d("OpenFoodFactsService", "Calcium fields: 100g=${nutriments.calcium100g}, regular=${nutriments.calcium}, value=${nutriments.calciumValue}")
                        AppLogger.d("OpenFoodFactsService", "Iron fields: 100g=${nutriments.iron100g}, regular=${nutriments.iron}, value=${nutriments.ironValue}")
                    }
                    Result.success(body)
                } else {
                    Result.failure(ProductNotFoundException())
                }
            } else {
                Result.failure(httpError(response))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Searches for products by text query from Open Food Facts API.
     * Supports multilingual search, popularity sorting, whole foods filtering, and nutrition filtering.
     * Includes retry logic for network timeouts and connection issues.
     * 
     * @param requireCompleteNutrition If true, only returns products with at least kcal data.
     *                                  If false, returns all products but still filters client-side for quality.
     */
    suspend fun searchProducts(
        searchTerms: String,
        pageSize: Int = 20,
        languageCode: String? = null,
        wholeFoodsOnly: Boolean = false,
        requireCompleteNutrition: Boolean = true,
        page: Int = 1
    ): Result<SearchResponse> {
        var lastException: Exception? = null
        
        // Optimized fields to request - reduces payload size significantly
        val requestedFields = "product_name,product_name_en,product_name_es,product_name_pt,brands,image_url,image_front_url,image_nutrition_url,nutriments,nova_group,categories_tags,quantity,serving_size"
        
        // Retry up to 3 times for network issues
        for (attempt in 0 until 3) {
            try {
                // Get more results when filtering to ensure we have enough after filtering
                val searchPageSize = if (wholeFoodsOnly || requireCompleteNutrition) pageSize * 3 else pageSize
                
                val response = api.searchProducts(
                    searchTerms = searchTerms,
                    pageSize = searchPageSize,
                    languageCode = languageCode,
                    sortBy = "popularity",
                    page = page,
                    fields = requestedFields
                )
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    
                    // Apply client-side filtering
                    @Suppress("USELESS_ELVIS") // Gson leaves the list null when the field is missing
                    val filteredProducts = (body.products ?: emptyList())
                        .filter { product ->
                            // Filter out products without names
                            product.productName != null
                        }
                        .filter { product ->
                            // Filter for complete nutrition if required
                            if (requireCompleteNutrition) {
                                hasCompleteNutrition(product, requireAllMacros = false)
                            } else {
                                true
                            }
                        }
                        .filter { product ->
                            // Filter for whole foods if requested
                            if (wholeFoodsOnly) {
                                isWholeFood(product)
                            } else {
                                true
                            }
                        }
                        .take(pageSize)
                    
                    val filteredResponse = body.copy(products = filteredProducts)
                    AppLogger.d("OpenFoodFactsService", "Search successful for '$searchTerms' (wholeFoods: $wholeFoodsOnly, nutritionFilter: $requireCompleteNutrition): ${filteredProducts.size} results found")
                    return Result.success(filteredResponse)
                } else {
                    // HTTP errors (429, 503...) are not retried: that only adds load on a busy server
                    lastException = httpError(response)
                    break
                }
            } catch (e: Exception) {
                lastException = e
                if (e is OfflineModeException) break
                AppLogger.w("OpenFoodFactsService", "Search attempt ${attempt + 1} failed for '$searchTerms'", e)
                
                // Only genuine network blips are retried
                if (!FoodLookupErrorClassifier.isRetryable(e)) break
                
                // Wait before retrying (exponential backoff)
                if (attempt < 2) {
                    kotlinx.coroutines.delay(1000L * (attempt + 1))
                }
            }
        }
        
        AppLogger.e("OpenFoodFactsService", "Search failed for '$searchTerms' after all retries", lastException)
        return Result.failure(lastException ?: Exception("Unknown error"))
    }
    
    /**
     * Determines if a product is considered a "whole food" based on NOVA classification
     * and specific category tags. Combines both approaches for maximum accuracy.
     */
    private fun isWholeFood(product: Product): Boolean {
        // Primary check: NOVA classification
        product.novaGroup?.let { novaGroup ->
            // NOVA Group 1: Unprocessed or minimally processed foods
            // NOVA Group 2: Processed culinary ingredients (also considered whole foods)
            if (novaGroup == 1 || novaGroup == 2) {
                return true
            }
            // NOVA Group 3: Processed foods
            // NOVA Group 4: Ultra-processed foods
            // Both should be excluded from whole foods
            if (novaGroup == 3 || novaGroup == 4) {
                return false
            }
        }
        
        // Secondary check: Specific whole food category tags
        product.categoriesTags?.let { categoryTags ->
            val wholeFoodCategories = setOf(
                // Fruits and vegetables
                "en:fruits",
                "en:vegetables", 
                "en:fresh-foods",
                
                // Nuts and seeds
                "en:nuts",
                "en:seeds",
                
                // Legumes
                "en:legumes",
                "en:pulses",
                
                // Whole grains (unprocessed)
                "en:whole-grains",
                
                // Meat and fish
                "en:meat",
                "en:fish",
                "en:seafood",
                
                // Dairy (basic only - exclude processed dairy products)
                "en:dairy",
                "en:milk",
                
                // Eggs
                "en:eggs"
            )
            
            // Check if any category tag matches whole food categories
            val hasWholeFoodCategory = categoryTags.any { tag -> 
                wholeFoodCategories.any { wholeFoodTag -> tag.startsWith(wholeFoodTag) }
            }
            
            // But exclude processed foods even if they have whole food categories
            val processedFoodCategories = setOf(
                "en:breakfast-cereals",
                "en:cereals-and-potatoes",
                "en:snacks",
                "en:beverages",
                "en:fruit-juices",
                "en:processed-foods",
                "en:frozen-foods",
                "en:canned-foods",
                "en:desserts",
                "en:dairy-desserts",
                "en:fermented-dairy-desserts",
                "en:yogurts-with-fruits",
                "en:flavored-yogurts",
                "en:chocolate-products",
                "en:sweetened-products"
            )
            
            val hasProcessedCategory = categoryTags.any { tag ->
                processedFoodCategories.any { processedTag -> tag.startsWith(processedTag) }
            }
            
            return hasWholeFoodCategory && !hasProcessedCategory
        }
        
        // Last resort: Raw categories with processed food exclusion
        val categories = product.categories?.lowercase() ?: ""
        
        // Exclude processed foods
        val processedKeywords = listOf(
            "cereales", "cereals", "granola", "muesli", "desayunos", "breakfast",
            "snacks", "bocadillos", "bebidas", "beverages", "jugos", "juices",
            "procesado", "processed", "enlatado", "canned", "congelado", "frozen",
            "pan", "bread", "pasta", "galletas", "cookies",
            "postres", "desserts", "yogures de frutas", "yogurts with fruits",
            "chocolate", "sweetened", "edulcorado", "flavored", "saborizado"
        )
        
        val isProcessed = processedKeywords.any { keyword -> 
            categories.contains(keyword) 
        }
        
        if (isProcessed) {
            return false
        }
        
        // Include whole foods
        val wholeFoodKeywords = listOf(
            "fruits", "frutas", "vegetables", "verduras", "fresh", "fresco",
            "nuts", "nueces", "seeds", "semillas", "legumes", "legumbres",
            "meat", "carne", "fish", "pescado", "dairy", "lacteos", "eggs", "huevos"
        )
        
        return wholeFoodKeywords.any { keyword ->
            categories.contains(keyword)
        }
    }
    
    /**
     * Checks if a product has complete nutritional information.
     * 
     * @param product The product to check
     * @param requireAllMacros If true, requires kcal + carbs + fats + protein. If false, only requires kcal.
     * @return True if the product has the required nutritional data
     * 
     * Note: OFF uses `_100g` suffix for both solids (per 100g) and liquids (per 100ml),
     * so this check works for both food and beverages.
     */
    private fun hasCompleteNutrition(product: Product, requireAllMacros: Boolean = false): Boolean {
        val nutriments = product.nutriments ?: return false
        
        // Minimum: must have kcal (works for both 100g and 100ml products)
        val hasKcal = nutriments.energyKcal100g != null
        
        if (!requireAllMacros) return hasKcal
        
        // Ideal: must have kcal + carbs + fats + protein
        return hasKcal && 
               nutriments.carbohydrates100g != null &&
               nutriments.fat100g != null &&
               nutriments.proteins100g != null
    }
}
