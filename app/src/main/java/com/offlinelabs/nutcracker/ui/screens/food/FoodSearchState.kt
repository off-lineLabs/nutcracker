package com.offlinelabs.nutcracker.ui.screens.food

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.offlinelabs.nutcracker.data.service.FoodLookupError
import com.offlinelabs.nutcracker.data.service.FoodSearchThrottle
import com.offlinelabs.nutcracker.data.service.SearchPage
import com.offlinelabs.nutcracker.data.service.SearchProgress
import java.util.UUID

/** Tells a rotation (same process) from a restore after process death. */
private val processToken = UUID.randomUUID().toString()

/**
 * What the search screen shows. A search runs only for a [submittedQuery]; editing [query] changes
 * nothing else, except that emptying the field goes back to the initial state.
 *
 * Saved across rotation; the results are not, they come back from the service's cache. Nothing is
 * requested after process death: only a search that was still running in this process runs again.
 */
@Stable
internal class FoodSearchState(
    query: String = "",
    wholeFoodsOnly: Boolean = false,
    submittedQuery: String? = null,
    submitId: Int = 0,
    error: FoodLookupError? = null,
    /** The first page of [submittedQuery] still has to be asked for. */
    var needsRequest: Boolean = false
) {
    var query by mutableStateOf(query)
        private set
    var wholeFoodsOnly by mutableStateOf(wholeFoodsOnly)
    var submittedQuery by mutableStateOf(submittedQuery)
        private set

    /** Bumped by each submit, so the same query can run again. */
    var submitId by mutableIntStateOf(submitId)
        private set

    /** Why the last search failed (never [FoodLookupError.NotFound]: that is an empty result). */
    var error by mutableStateOf(error)
    var pages by mutableStateOf<List<SearchPage>>(emptyList())
    var progress by mutableStateOf<SearchProgress>(SearchProgress.Requesting)
    var isLoading by mutableStateOf(needsRequest)
    var isLoadingMore by mutableStateOf(false)

    /** A further page failed; no more are asked for until the next search. */
    var pagingFailed by mutableStateOf(false)

    /** The "search more results" button, shown when the filters left nothing to scroll. */
    var moreRequested by mutableStateOf(false)

    fun onQueryChange(text: String) {
        query = text
        if (text.isEmpty()) {
            submittedQuery = null
            needsRequest = false
            reset()
        }
    }

    /** Starts a search for [text]; false when it is too short to search. */
    fun submit(text: String): Boolean {
        val trimmed = text.trim()
        if (!FoodSearchThrottle.isSearchable(trimmed)) return false
        // Already on its way
        if ((isLoading || isLoadingMore) && trimmed.equals(submittedQuery, ignoreCase = true)) return true
        submittedQuery = trimmed
        submitId++
        needsRequest = true
        reset()
        isLoading = true
        return true
    }

    private fun reset() {
        pages = emptyList()
        error = null
        progress = SearchProgress.Requesting
        isLoading = false
        isLoadingMore = false
        pagingFailed = false
        moreRequested = false
    }

    companion object {
        val Saver: Saver<FoodSearchState, Any> = listSaver<FoodSearchState, Any?>(
            save = {
                listOf(
                    it.query, it.wholeFoodsOnly, it.submittedQuery, it.submitId, it.error?.name,
                    if (it.needsRequest) processToken else null
                )
            },
            restore = { saved ->
                FoodSearchState(
                    query = saved[0] as String,
                    wholeFoodsOnly = saved[1] as Boolean,
                    submittedQuery = saved[2] as String?,
                    submitId = saved[3] as Int,
                    error = (saved[4] as String?)?.let { FoodLookupError.valueOf(it) },
                    needsRequest = saved[5] == processToken
                )
            }
        )
    }
}
