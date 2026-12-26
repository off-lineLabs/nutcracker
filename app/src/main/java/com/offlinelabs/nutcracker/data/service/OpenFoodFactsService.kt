package com.offlinelabs.nutcracker.data.service

import com.offlinelabs.nutcracker.data.network.OfflineModeException
import com.offlinelabs.nutcracker.data.model.OpenFoodFactsResponse
import com.offlinelabs.nutcracker.data.model.Product
import com.offlinelabs.nutcracker.data.model.SearchResponse
import com.offlinelabs.nutcracker.data.model.hasName
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import com.offlinelabs.nutcracker.util.logger.AppLogger
import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException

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

private const val SEARCH_FIELDS =
    "product_name,product_name_en,product_name_es,product_name_pt,brands,image_url,image_front_url," +
        "image_nutrition_url,nutriments,nova_group,categories_tags,quantity,serving_size"

/** The `User-Agent` Open Food Facts asks for: app, version and contact, nothing about the device. */
fun openFoodFactsUserAgent(versionName: String): String = "NutCracker/$versionName (online@offline-labs.com)"

class OpenFoodFactsService(
    private val api: OpenFoodFactsApi,
    private val hasInternet: () -> Boolean = { true },
    clock: () -> Long = ::monotonicMillis,
    private val sleep: suspend (Long) -> Unit = { delay(it) }
) {
    private val limiter = SearchRateLimiter(clock = clock, sleep = sleep)
    private val cache = SearchCache(clock = clock)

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
    
    /** The cached page [page] of a search, without any request; null when not cached. */
    fun cachedPage(query: String, languageCode: String?, page: Int): SearchPage? =
        cache.get(query, languageCode, page)?.toPage(page)

    /**
     * One page of a text search, from the cache or from Open Food Facts. Products without a name or
     * calories are left out; the "whole foods" filter is the caller's ([isWholeFood]).
     *
     * Requests wait for the client-side cap, and a busy server or dropped connection is retried
     * once (see [FoodLookupErrorClassifier.retryDelayMillis]). [onProgress] reports both.
     */
    suspend fun searchProducts(
        query: String,
        languageCode: String? = null,
        page: Int = 1,
        onProgress: (SearchProgress) -> Unit = {}
    ): Result<SearchPage> {
        val searchTerms = query.trim()
        cachedPage(searchTerms, languageCode, page)?.let { return Result.success(it) }

        var retried = false
        while (true) {
            limiter.acquire { onProgress(SearchProgress.WaitingForSlot) }
            onProgress(if (retried) SearchProgress.Retrying else SearchProgress.Requesting)
            val error = try {
                val response = api.searchProducts(
                    searchTerms = searchTerms,
                    pageSize = FoodSearchThrottle.PAGE_SIZE,
                    languageCode = languageCode,
                    sortBy = "popularity",
                    page = page,
                    fields = SEARCH_FIELDS
                )
                val body = response.body()
                if (response.isSuccessful && body != null) {
                    cache.put(searchTerms, languageCode, page, body)
                    val result = body.toPage(page)
                    AppLogger.d("OpenFoodFactsService", "Search '$searchTerms' page $page: ${result.products.size} usable results")
                    return Result.success(result)
                }
                httpError(response)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e
            }

            val wait = if (retried) null else FoodLookupErrorClassifier.retryDelayMillis(error, hasInternet())
            if (wait == null) {
                AppLogger.e("OpenFoodFactsService", "Search failed for '$searchTerms' page $page", error)
                return Result.failure(error)
            }
            AppLogger.w("OpenFoodFactsService", "Search for '$searchTerms' failed, retrying in $wait ms", error)
            onProgress(SearchProgress.WaitingToRetry(wait))
            sleep(wait)
            retried = true
        }
    }

    private fun SearchResponse.toPage(page: Int): SearchPage {
        @Suppress("USELESS_ELVIS") // Gson leaves the list null when the field is missing
        val raw: List<Product> = products ?: emptyList()
        return SearchPage(
            products = raw.filter { it.hasName() && hasCompleteNutrition(it) },
            hasMore = FoodSearchThrottle.hasMoreResults(raw.size, page, count)
        )
    }
    
    /**
     * Determines if a product is considered a "whole food" based on NOVA classification
     * and specific category tags. Combines both approaches for maximum accuracy.
     */
    fun isWholeFood(product: Product): Boolean {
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
     * A product needs at least kcal to be listed. OFF uses the `_100g` suffix for both solids (per
     * 100 g) and liquids (per 100 ml), so this works for food and beverages.
     */
    private fun hasCompleteNutrition(product: Product): Boolean =
        product.nutriments?.energyKcal100g != null
}
