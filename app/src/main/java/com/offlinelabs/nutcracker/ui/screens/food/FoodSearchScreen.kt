package com.offlinelabs.nutcracker.ui.screens.food

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.AppLanguage
import com.offlinelabs.nutcracker.data.mapper.FoodInfoMapper
import com.offlinelabs.nutcracker.data.model.FoodInfo
import com.offlinelabs.nutcracker.data.model.MealCategory
import com.offlinelabs.nutcracker.data.model.OpenFoodFactsResponse
import com.offlinelabs.nutcracker.data.model.Product
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import com.offlinelabs.nutcracker.data.model.getLocalizedProductName
import com.offlinelabs.nutcracker.data.network.NetworkStatus
import com.offlinelabs.nutcracker.data.service.FoodLookupError
import com.offlinelabs.nutcracker.data.service.FoodLookupErrorClassifier
import com.offlinelabs.nutcracker.data.service.FoodSearchThrottle
import com.offlinelabs.nutcracker.data.service.OpenFoodFactsService
import com.offlinelabs.nutcracker.ui.components.AppTopBar
import com.offlinelabs.nutcracker.ui.components.dialogs.FoodInfoDialog
import com.offlinelabs.nutcracker.ui.components.dialogs.ServingSizeDialog
import com.offlinelabs.nutcracker.ui.components.mealcategory.MealCategoriesDialog
import com.offlinelabs.nutcracker.ui.navigation.AppNavigator
import com.offlinelabs.nutcracker.ui.navigation.Screen
import com.offlinelabs.nutcracker.util.logger.AppLogger
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 10

/**
 * What the search screen shows. The query and the filter are saved across rotation; the results
 * live as long as the screen does, so Food Info and the serving size dialog (shown over it) can
 * come and go without losing them (E-020).
 */
@Stable
internal class FoodSearchState(query: String = "", wholeFoodsOnly: Boolean = false) {
    var query by mutableStateOf(query)
    var wholeFoodsOnly by mutableStateOf(wholeFoodsOnly)
    var results by mutableStateOf<List<Product>>(emptyList())
    var isLoading by mutableStateOf(false)
    var isLoadingMore by mutableStateOf(false)
    var hasSearched by mutableStateOf(false)
    /** Why the last search failed (never [FoodLookupError.NotFound]: that is an empty result). */
    var error by mutableStateOf<FoodLookupError?>(null)

    /** Bumped by Retry so the search runs again for the same query. */
    var retryTick by mutableIntStateOf(0)

    companion object {
        val Saver: Saver<FoodSearchState, Any> = listSaver(
            save = { listOf(it.query, it.wholeFoodsOnly) },
            restore = { FoodSearchState(it[0] as String, it[1] as Boolean) }
        )
    }
}

private fun AppLanguage.searchCode(): String = when (this) {
    AppLanguage.SPANISH -> "es"
    AppLanguage.PORTUGUESE -> "pt"
    AppLanguage.ENGLISH -> "en"
}

/**
 * Runs the debounced search for [state]'s query: the first page after a pause in typing, then
 * further pages only when the user scrolls near the end of the list (up to [FoodSearchThrottle.MAX_PAGES]),
 * so a query doesn't fire several requests at a rate-limited server. Cancelled (with any paging)
 * when the query or filter changes.
 */
@Composable
private fun SearchEffect(
    state: FoodSearchState,
    service: OpenFoodFactsService,
    language: AppLanguage,
    offline: Boolean,
    listState: LazyListState
) {
    val context = LocalContext.current
    LaunchedEffect(state.query, state.wholeFoodsOnly, state.retryTick, offline) {
        if (offline || state.query.isBlank()) {
            // Fully offline mode shows a notice instead of searching
            state.results = emptyList()
            state.hasSearched = false
            state.error = null
            state.isLoading = false
            state.isLoadingMore = false
            return@LaunchedEffect
        }
        if (!FoodSearchThrottle.isSearchable(state.query)) return@LaunchedEffect
        delay(FoodSearchThrottle.DEBOUNCE_MS)
        val query = state.query.trim()
        state.isLoading = true
        state.isLoadingMore = false
        state.error = null
        state.results = emptyList()
        var lastPageFull = false
        try {
            service.searchProducts(
                searchTerms = query,
                pageSize = PAGE_SIZE,
                languageCode = language.searchCode(),
                wholeFoodsOnly = state.wholeFoodsOnly,
                requireCompleteNutrition = true
            ).fold(
                onSuccess = { response ->
                    val products = response.products.filter { it.productName != null }
                    state.results = products
                    lastPageFull = products.size >= PAGE_SIZE
                },
                onFailure = { error ->
                    AppLogger.exception("FoodSearch", "Food search failed", error, mapOf("query" to query))
                    state.error = FoodLookupErrorClassifier.classify(error, NetworkStatus.hasInternet(context))
                        .takeIf { it != FoodLookupError.NotFound } ?: FoodLookupError.Other
                }
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLogger.exception("FoodSearch", "Food search failed", e, mapOf("query" to query))
            state.error = FoodLookupErrorClassifier.classify(e, NetworkStatus.hasInternet(context))
        } finally {
            state.hasSearched = true
            state.isLoading = false
        }

        // Further pages on demand; a failure here is silent because the first page is shown
        var loadedPages = 1
        try {
            while (FoodSearchThrottle.canLoadMore(lastPageFull, loadedPages)) {
                snapshotFlow {
                    val info = listState.layoutInfo
                    FoodSearchThrottle.isNearEnd(info.visibleItemsInfo.lastOrNull()?.index ?: -1, info.totalItemsCount)
                }.first { it }
                state.isLoadingMore = true
                val more = service.searchProducts(
                    searchTerms = query,
                    pageSize = PAGE_SIZE,
                    languageCode = language.searchCode(),
                    wholeFoodsOnly = state.wholeFoodsOnly,
                    requireCompleteNutrition = true,
                    page = loadedPages + 1
                ).getOrNull()?.products?.filter { it.productName != null } ?: break
                loadedPages++
                lastPageFull = more.size >= PAGE_SIZE
                val existing = state.results.mapNotNull { it.productName }.toSet()
                state.results = state.results + more.filter { it.productName !in existing }
                state.isLoadingMore = false
                delay(300) // be gentle with the API
            }
        } finally {
            state.isLoadingMore = false
        }
    }
}

/**
 * Search Food as a screen: a search field under the top bar, the filter, and the results. Picking a
 * result opens Food Info (then the serving size) over this screen; Back from Food Info returns to
 * the results as they were. Logging goes through [FoodFlowController.saveFood] and returns to the
 * dashboard, which shows the outcome.
 */
@Composable
fun FoodSearchScreen(controller: FoodFlowController, navigator: AppNavigator) {
    val context = LocalContext.current
    val app = context.applicationContext as FoodLogApplication
    val language = app.settingsManager.currentAppLanguage
    val state = rememberSaveable(saver = FoodSearchState.Saver) { FoodSearchState() }
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    var foodInfo by remember { mutableStateOf<FoodInfo?>(null) }
    var servingFood by remember { mutableStateOf<FoodInfo?>(null) }
    var showCategories by rememberSaveable { mutableStateOf(false) }
    val categories by remember { controller.repository.getVisibleMealCategories() }
        .collectAsState(initial = emptyList<MealCategory>())
    val processErrorText = stringResource(R.string.unable_to_process_food_info)

    val offline = app.settingsManager.offlineMode
    SearchEffect(state, app.openFoodFactsService, language, offline, listState)
    ShowFoodFlowMessages(controller, snackbarHostState)

    Scaffold(
        topBar = { AppTopBar(title = stringResource(R.string.search_food), onBack = { navigator.back() }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        if (offline) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)
            ) {
                com.offlinelabs.nutcracker.ui.components.OfflineModeNotice(app.settingsManager)
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { state.query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.search_food_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { state.query = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.clear))
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() })
            )

            // The whole row is the switch (E-004)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .toggleable(
                        value = state.wholeFoodsOnly,
                        role = Role.Switch,
                        onValueChange = { state.wholeFoodsOnly = it }
                    ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.whole_foods_only),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = state.wholeFoodsOnly, onCheckedChange = null)
            }

            Spacer(Modifier.height(8.dp))

            when {
                state.isLoading -> CenteredMessage {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.search_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                state.error != null -> CenteredMessage {
                    Icon(
                        Icons.Filled.Error, contentDescription = null,
                        tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(lookupErrorMessage(state.error)),
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { state.retryTick++ }) { Text(stringResource(R.string.retry)) }
                }

                state.hasSearched && state.results.isEmpty() -> CenteredMessage {
                    Icon(
                        Icons.Filled.SearchOff, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    NoResultsText()
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.search_no_results_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                state.results.isNotEmpty() -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.wholeFoodsOnly) {
                        item { WholeFoodsHint() }
                    }
                    items(state.results) { product ->
                        ProductSearchResultItem(
                            product = product,
                            currentLanguage = language,
                            onClick = {
                                // Open Food Info over this screen; the results stay where they are
                                val info = FoodInfoMapper.mapToFoodInfo(
                                    OpenFoodFactsResponse(status = 1, statusVerbose = "found", product = product),
                                    currentLanguage = language
                                )
                                if (info != null) {
                                    foodInfo = info
                                } else {
                                    scope.launch { snackbarHostState.showSnackbar(processErrorText) }
                                }
                            }
                        )
                    }
                    if (state.isLoadingMore) {
                        item { LoadingMoreRow() }
                    }
                }

                else -> CenteredMessage {
                    Icon(
                        Icons.Filled.Search, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.search_food_by_name),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.search_food_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    // Food Info steps aside while its serving size dialog is open
    foodInfo?.let { info ->
        if (servingFood == null) {
            FoodInfoDialog(
                foodInfo = info,
                onBack = { foodInfo = null },
                onSelect = { servingFood = info }
            )
        }
    }
    servingFood?.let { info ->
        fun save(value: Double, unit: ServingSizeUnit, isVisible: Boolean, checkIn: Boolean, ids: List<Long>, message: String) {
            servingFood = null
            foodInfo = null
            controller.saveFood(info, value, unit, isVisible, checkIn, ids, categories, message)
            navigator.popTo(Screen.Dashboard)
        }
        ServingSizeDialog(
            foodInfo = info,
            barcode = null,
            onDismiss = {
                // Back to the results
                servingFood = null
                foodInfo = null
            },
            onSaveAndCheckIn = { value, unit, ids ->
                save(value, unit, true, true, ids, context.getString(R.string.meal_saved_and_checked_in))
            },
            onJustSave = { value, unit, ids ->
                save(value, unit, true, false, ids, context.getString(R.string.meal_saved_success))
            },
            onJustCheckIn = { value, unit, ids ->
                // Not listed in the Food tab, only logged
                save(value, unit, false, true, ids, context.getString(R.string.check_in_completed_success))
            },
            categories = categories,
            onManageCategories = { showCategories = true }
        )
    }
    if (showCategories) {
        val repository = controller.repository
        MealCategoriesDialog(
            categories = categories,
            onDismiss = { showCategories = false },
            onAdd = { name -> scope.launch { repository.upsertMealCategory(MealCategory(name = name)) } },
            // A renamed built-in category keeps the typed text from then on
            onRename = { category, name ->
                scope.launch { repository.upsertMealCategory(category.copy(name = name, defaultKey = null)) }
            },
            onDelete = { category -> scope.launch { repository.deleteMealCategory(category.id) } },
            onReorder = { ids -> scope.launch { repository.applyMealCategoryOrder(ids) } }
        )
    }
}

@Composable
private fun CenteredMessage(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 32.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) { content() }
    }
}

@Composable
private fun NoResultsText() {
    val noResultsText = stringResource(R.string.search_no_results)
    val openFoodFactsText = stringResource(R.string.open_food_facts)
    val linkColor = MaterialTheme.colorScheme.primary
    val text = buildAnnotatedString {
        val index = noResultsText.indexOf(openFoodFactsText)
        if (index != -1) {
            append(noResultsText.substring(0, index))
            // LinkAnnotation.Url opens the link via LocalUriHandler automatically
            withLink(
                LinkAnnotation.Url(
                    url = "https://world.openfoodfacts.org/",
                    styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
                )
            ) { append(openFoodFactsText) }
            append(noResultsText.substring(index + openFoodFactsText.length))
        } else {
            append(noResultsText)
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun WholeFoodsHint() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.FilterList, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.showing_whole_foods_only),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LoadingMoreRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.loading_more_results),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProductSearchResultItem(product: Product, currentLanguage: AppLanguage, onClick: () -> Unit) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = product.imageFrontUrl ?: product.imageUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(60.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(secondary.copy(alpha = 0.1f)),
                error = painterResource(android.R.drawable.ic_menu_gallery)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.getLocalizedProductName(currentLanguage),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!product.brands.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = product.brands,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                product.nutriments?.let { nutriments ->
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        nutriments.energyKcal100g?.let { calories ->
                            Text(
                                text = stringResource(R.string.kcal_per_100g_format, calories.toInt()),
                                style = MaterialTheme.typography.labelMedium,
                                color = secondary
                            )
                        }
                        nutriments.proteins100g?.let { proteins ->
                            Text(
                                text = " • ${stringResource(R.string.protein_format, proteins.toInt())}",
                                style = MaterialTheme.typography.labelMedium,
                                color = secondary
                            )
                        }
                    }
                }
            }
            Icon(
                Icons.Filled.ChevronRight, contentDescription = null,
                tint = secondary, modifier = Modifier.size(20.dp)
            )
        }
    }
}
