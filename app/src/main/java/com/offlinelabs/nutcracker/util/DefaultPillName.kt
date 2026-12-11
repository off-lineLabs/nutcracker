package com.offlinelabs.nutcracker.util

import android.content.Context
import android.content.res.Configuration
import com.offlinelabs.nutcracker.R
import java.util.Locale

/**
 * The default supplement is stored with its first-run name. To follow the current language,
 * a stored name that equals the default of any shipped language is shown as the current default.
 */
fun localizeDefaultName(stored: String, knownDefaults: Collection<String>, currentDefault: String): String =
    if (knownDefaults.any { it == stored }) currentDefault else stored

private val shippedLocales = listOf(Locale.ENGLISH, Locale("es", "ES"), Locale("pt", "BR"))

/** [stored] pill name, with the original default replaced by the current language's default. */
fun displayPillName(context: Context, stored: String): String {
    val known = shippedLocales.map { locale ->
        val config = Configuration(context.resources.configuration).apply { setLocale(locale) }
        context.createConfigurationContext(config).getString(R.string.default_pill_name)
    }
    return localizeDefaultName(stored, known, context.getString(R.string.default_pill_name))
}
