package com.offlinelabs.nutcracker.ui.screens.food

import androidx.annotation.StringRes
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.service.FoodLookupError

/** The message for a failed online food search. */
@StringRes
fun lookupErrorMessage(error: FoodLookupError?): Int = when (error) {
    FoodLookupError.NoInternet -> R.string.lookup_error_no_internet
    FoodLookupError.ServiceUnavailable -> R.string.lookup_error_unavailable
    FoodLookupError.NotFound -> R.string.search_no_results
    else -> R.string.search_error_friendly
}
