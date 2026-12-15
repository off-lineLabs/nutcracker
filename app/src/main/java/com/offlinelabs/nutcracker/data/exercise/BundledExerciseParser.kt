package com.offlinelabs.nutcracker.data.exercise

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.offlinelabs.nutcracker.data.model.ExternalExercise
import java.io.InputStream

/** Pure, JVM-testable parsing of the bundled exercise assets (tree API: no reflection, R8-safe). */
object BundledExerciseParser {

    data class Manifest(
        val schemaVersion: Int,
        val dataVersion: String,
        val languages: List<String>,
        val exerciseCount: Int
    )

    data class CoreExercise(
        val id: String,
        val category: String,
        val level: String,
        val force: String?,
        val mechanic: String?,
        val equipment: String?,
        val primaryMuscles: List<String>,
        val secondaryMuscles: List<String>,
        val imageCount: Int
    )

    data class Translation(val name: String?, val instructions: List<String>?)

    const val DEFAULT_LANGUAGE = "en"

    private fun parse(json: String): JsonElement = JsonParser.parseString(json)

    private fun JsonObject.str(key: String): String? =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString

    private fun JsonObject.strList(key: String): List<String> =
        (get(key) as? JsonArray)?.mapNotNull { if (it.isJsonPrimitive) it.asString else null }.orEmpty()

    fun parseManifest(json: String): Manifest {
        val o = parse(json).asJsonObject
        return Manifest(
            schemaVersion = o.get("schemaVersion")?.asInt ?: 1,
            dataVersion = o.str("dataVersion").orEmpty(),
            languages = o.strList("languages"),
            exerciseCount = o.get("exerciseCount")?.asInt ?: 0
        )
    }

    fun parseCore(json: String): List<CoreExercise> =
        parse(json).asJsonArray.map { el ->
            val o = el.asJsonObject
            CoreExercise(
                id = o.str("id").orEmpty(),
                category = o.str("category").orEmpty(),
                level = o.str("level").orEmpty(),
                force = o.str("force"),
                mechanic = o.str("mechanic"),
                equipment = o.str("equipment"),
                primaryMuscles = o.strList("primaryMuscles"),
                secondaryMuscles = o.strList("secondaryMuscles"),
                imageCount = o.get("imageCount")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0
            )
        }.filter { it.id.isNotEmpty() }

    fun parseTranslations(json: String): Map<String, Translation> {
        val result = HashMap<String, Translation>()
        for ((id, el) in parse(json).asJsonObject.entrySet()) {
            val o = el as? JsonObject ?: continue
            val instr = if (o.has("instructions") && o.get("instructions").isJsonArray) o.strList("instructions") else null
            result[id] = Translation(o.str("name"), instr)
        }
        return result
    }

    fun parseManifest(stream: InputStream): Manifest = parseManifest(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    fun parseCore(stream: InputStream): List<CoreExercise> = parseCore(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    fun parseTranslations(stream: InputStream): Map<String, Translation> =
        parseTranslations(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })

    /**
     * Builds the exercise list. Each exercise uses [primary] (the active language) when available and
     * falls back to [fallback] (English) per id / name / instructions.
     */
    fun build(
        core: List<CoreExercise>,
        primary: Map<String, Translation>,
        fallback: Map<String, Translation>
    ): List<ExternalExercise> = core.map { c ->
        val p = primary[c.id]
        val f = fallback[c.id]
        val name = p?.name?.takeIf { it.isNotBlank() } ?: f?.name?.takeIf { it.isNotBlank() } ?: c.id
        val instructions = p?.instructions?.takeIf { it.isNotEmpty() } ?: f?.instructions.orEmpty()
        ExternalExercise(
            id = c.id,
            name = name,
            force = c.force,
            level = c.level,
            mechanic = c.mechanic,
            equipment = c.equipment,
            primaryMuscles = c.primaryMuscles,
            secondaryMuscles = c.secondaryMuscles,
            instructions = instructions,
            category = c.category,
            images = ExerciseAssetPaths.imagePaths(c.id, c.imageCount)
        )
    }
}

/** Pure id -> path derivations. */
object ExerciseAssetPaths {
    const val IMAGE_BASE_URL = "https://raw.githubusercontent.com/off-lineLabs/exercises.json/master/exercises/"
    const val ASSET_ROOT = "exercises"

    /** Relative image paths in the format of the old exercises.json (`<id>/images/<n>.jpg`). */
    fun imagePaths(id: String, imageCount: Int): List<String> =
        (0 until imageCount).map { "$id/images/$it.jpg" }

    fun fullImageUrls(id: String, imageCount: Int = 2): List<String> =
        imagePaths(id, imageCount).map { IMAGE_BASE_URL + it }

    /** Path inside the APK assets folder. */
    fun thumbAssetPath(id: String): String = "$ASSET_ROOT/thumbs/$id.webp"

    /** Coil-loadable model. */
    fun thumbnailModel(id: String): String = "file:///android_asset/${thumbAssetPath(id)}"
}
