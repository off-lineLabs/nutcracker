package com.offlinelabs.nutcracker.data.exercise

import android.content.Context
import com.offlinelabs.nutcracker.data.model.ExternalExercise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/** Thin Android wrapper reading the bundled exercise assets; caches per language. */
class BundledExerciseRepository(private val context: Context) {
    private val mutex = Mutex()
    private var cachedLanguage: String? = null
    private var cachedList: List<ExternalExercise>? = null
    private var cachedEnglish: List<ExternalExercise>? = null
    private var manifest: BundledExerciseParser.Manifest? = null
    private var core: List<BundledExerciseParser.CoreExercise>? = null
    private var enTranslations: Map<String, BundledExerciseParser.Translation>? = null

    private fun currentLanguage(): String =
        context.resources.configuration.locales[0]?.language ?: BundledExerciseParser.DEFAULT_LANGUAGE

    private fun open(path: String) = context.assets.open("${ExerciseAssetPaths.ASSET_ROOT}/$path")

    private fun loadTranslations(lang: String): Map<String, BundledExerciseParser.Translation> =
        try {
            open("i18n/$lang.json").use { BundledExerciseParser.parseTranslations(it) }
        } catch (_: FileNotFoundException) {
            emptyMap()
        }

    suspend fun getAll(): List<ExternalExercise> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val lang = currentLanguage()
            cachedList?.takeIf { cachedLanguage == lang }?.let { return@withLock it }
            val m = manifest ?: open("manifest.json").use { BundledExerciseParser.parseManifest(it) }.also { manifest = it }
            val c = core ?: open("core.json").use { BundledExerciseParser.parseCore(it) }.also { core = it }
            val en = enTranslations ?: loadTranslations(BundledExerciseParser.DEFAULT_LANGUAGE).also { enTranslations = it }
            val primary = if (lang != BundledExerciseParser.DEFAULT_LANGUAGE && lang in m.languages) loadTranslations(lang) else en
            val list = BundledExerciseParser.build(c, primary, en)
            cachedLanguage = lang
            cachedList = list
            list
        }
    }

    /** Exercises with English names regardless of the active language. */
    suspend fun getAllEnglish(): List<ExternalExercise> = withContext(Dispatchers.IO) {
        if (currentLanguage() == BundledExerciseParser.DEFAULT_LANGUAGE) return@withContext getAll()
        mutex.withLock {
            cachedEnglish?.let { return@withLock it }
        }
        getAll() // ensures core/en loaded
        mutex.withLock {
            cachedEnglish ?: BundledExerciseParser.build(core.orEmpty(), enTranslations.orEmpty(), enTranslations.orEmpty())
                .also { cachedEnglish = it }
        }
    }
}
