package com.offlinelabs.nutcracker.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Keeps colours in the theme layer (S-012). Outside `ui/theme/`, `Color(0x…)` literals are only
 * allowed in the files listed in [literalAllowlist], at most the listed number of times. This is a
 * ratchet: when a file gets fixed, lower or remove its entry. Tailwind / legacy grey hex values are
 * not allowed anywhere, except the entries in [greyAllowlist].
 */
class ColorLiteralTest {

    /** Relative path under `src/main/java/com/offlinelabs/nutcracker/` -> max literal count. */
    private val literalAllowlist = mapOf(
        // NOVA / Nutri-Score / Eco-Score badge colours (S-054, NOVA restyle in a later batch)
        "ui/components/dialogs/FoodInfoDialog.kt" to 17,
        "ui/components/dialogs/UnifiedMealDetailsDialog.kt" to 17,
        "ui/components/dialogs/SelectMealForCheckInDialog.kt" to 5,
        "ui/components/items/MealItem.kt" to 5,
        // Tailwind blue/red accents in the search dialog (S-078, food batch)
        "ui/components/dialogs/FoodSearchDialog.kt" to 9,
        // Header silver #C0C0C0, blue #60A5FA/#2196F3 accents (S-058, S-061, S-021, settings batch)
        "ui/screens/settings/SettingsScreen.kt" to 9,
        // Link blue in FAQ answers (help batch)
        "ui/screens/help/HelpScreen.kt" to 2
    )

    /** Grey hex values allowed despite [greyHexes], with the reason. Paths relative as above. */
    private val greyAllowlist = mapOf(
        // Calorie ring track is protected identity: kept exactly (S-039 may revisit)
        "ui/theme/Color.kt" to setOf("374151")
    )

    /** Tailwind gray-50…950 plus the Material-2 container grey the old light theme used. */
    private val greyHexes = listOf(
        "F9FAFB", "F3F4F6", "E5E7EB", "D1D5DB", "9CA3AF", "6B7280",
        "4B5563", "374151", "1F2937", "111827", "030712", "C6C6C7"
    )

    /** Removed legacy constant names that must not come back. */
    private val bannedNames = Regex(
        "\\b(Original\\w*(Gray|Grey)\\w*|NeutralLight\\d+|NeutralDark\\d+|Purple(Grey)?(40|80)|Pink(40|80)|" +
            "Brand\\w*LightTheme)\\b"
    )

    private val literal = Regex("(?<![A-Za-z0-9_])Color\\(0x")
    private val greyHex = Regex("(?i)(?:0x[0-9a-f]{2}|#)(" + greyHexes.joinToString("|") + ")(?![0-9a-f])")

    private val root: File by lazy { locateSourceRoot() }

    private fun sources(): List<Pair<String, File>> =
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath to it }
            .toList()

    @Test
    fun colorLiterals_outsideTheme_stayWithinAllowlist() {
        val problems = mutableListOf<String>()
        for ((path, file) in sources()) {
            if (path.startsWith("ui/theme/")) continue
            val count = file.readLines().filterNot { it.trimStart().startsWith("@Preview") }
                .sumOf { line -> literal.findAll(line).count() }
            if (count == 0) continue
            val max = literalAllowlist[path]
            when {
                max == null -> problems += "$path: $count Color(0x…) literal(s); use theme roles/tokens"
                count > max -> problems += "$path: $count Color(0x…) literals, allowlist max is $max"
            }
        }
        assertTrue("Colour literals outside ui/theme:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun allowlist_hasNoStaleEntries() {
        val paths = sources().map { it.first }.toSet()
        val stale = literalAllowlist.keys.filter { it !in paths }
        assertTrue("Allowlist entries for missing files: $stale", stale.isEmpty())
    }

    @Test
    fun tailwindGreys_areNotUsed() {
        val problems = mutableListOf<String>()
        for ((path, file) in sources()) {
            val allowed = greyAllowlist[path].orEmpty()
            file.readLines().forEachIndexed { i, line ->
                if (line.trimStart().startsWith("@Preview")) return@forEachIndexed
                greyHex.findAll(line).map { it.groupValues[1].uppercase() }
                    .filter { it !in allowed }
                    .forEach { problems += "$path:${i + 1}: grey #$it" }
                bannedNames.find(line)?.let { problems += "$path:${i + 1}: legacy colour ${it.value}" }
            }
        }
        assertTrue("Legacy greys / colour names:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    /** Flat UI 2013 palette (S-006) and Android-template purple/teal (S-010), in code or resources. */
    @Test
    fun flatUiAndTemplateColours_areGone() {
        val banned = Regex(
            "(?i)(?:0x[0-9a-f]{2}|#(?:[0-9a-f]{2})?)" +
                "(2C3E50|C0392B|34495E|E67E22|F39C12|6650A4|D0BCFF|CCC2DC|EFB8C8|625B71|7D5260|" +
                "BB86FC|6200EE|3700B3|03DAC5|018786)(?![0-9a-f])"
        )
        val main = root.resolve("../../../..").canonicalFile // src/main
        val problems = main.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { i, line ->
                    banned.find(line)?.let { "${file.relativeTo(main).invariantSeparatorsPath}:${i + 1}: ${it.value}" }
                }
            }.toList()
        assertTrue("Flat UI / template colours:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private fun locateSourceRoot(): File {
        val relative = "src/main/java/com/offlinelabs/nutcracker"
        // Gradle runs unit tests with the module dir as working dir; the IDE may use the project root.
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            listOf(File(dir, relative), File(dir, "app/$relative")).firstOrNull { it.isDirectory }?.let { return it }
            dir = dir.parentFile
        }
        error("Could not locate $relative from ${System.getProperty("user.dir")}")
    }
}
