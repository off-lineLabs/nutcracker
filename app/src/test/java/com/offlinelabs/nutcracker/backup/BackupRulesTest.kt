package com.offlinelabs.nutcracker.backup

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class BackupRulesTest {
    private val excluded = listOf("exercise_images", "food_images", "logs", "backups")

    private fun xml(name: String): File =
        listOf("src/main/res/xml/$name", "app/src/main/res/xml/$name").map(::File).first { it.exists() }

    private fun excludedFileDirs(section: Element): Set<String> {
        val nodes = section.getElementsByTagName("exclude")
        return (0 until nodes.length).map { nodes.item(it) as Element }
            .filter { it.getAttribute("domain") == "file" }
            .map { it.getAttribute("path") }.toSet()
    }

    private fun root(name: String): Element =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml(name)).documentElement

    private fun section(root: Element, tag: String): Element {
        val n = root.getElementsByTagName(tag)
        assertEquals("Missing <$tag>", 1, n.length)
        return n.item(0) as Element
    }

    @Test
    fun fullBackupContentExcludesPicturesZipsAndLogs() {
        assertTrue(excludedFileDirs(root("backup_rules.xml")).containsAll(excluded))
    }

    @Test
    fun cloudBackupAndDeviceTransferExcludePicturesZipsAndLogs() {
        val r = root("data_extraction_rules.xml")
        assertTrue(excludedFileDirs(section(r, "cloud-backup")).containsAll(excluded))
        assertTrue(excludedFileDirs(section(r, "device-transfer")).containsAll(excluded))
    }

    @Test
    fun rulesNeverExcludeDatabaseOrPreferences() {
        for (name in listOf("backup_rules.xml", "data_extraction_rules.xml")) {
            val nodes = root(name).getElementsByTagName("exclude")
            for (i in 0 until nodes.length) {
                val d = (nodes.item(i) as Element).getAttribute("domain")
                assertTrue(d != "database" && d != "sharedpref")
            }
        }
    }

    @Test
    fun backupDecisionFollowsSwitch() {
        assertFalse(BackupPolicy.shouldBackUp(false))
        assertTrue(BackupPolicy.shouldBackUp(true))
    }
}
