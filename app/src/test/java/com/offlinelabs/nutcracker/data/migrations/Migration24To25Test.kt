package com.offlinelabs.nutcracker.data.migrations

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.offlinelabs.nutcracker.data.AppDatabase
import com.offlinelabs.nutcracker.data.model.Pill
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A v24 database (pills without icon and reminder) keeps its pills and check-ins in v25. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration24To25Test {

    private val dbName = "migration_24_25_test.db"
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    private fun createV24WithData() {
        val statements = OldSchemaBuilder.statements(
            context, dbName, skipTables = emptySet(), skipIndices = emptySet(),
            keepCheckInContext = true, keepExerciseSets = true
        ) { _, sql -> sql }
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val raw = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            statements.forEach { raw.execSQL(it) }
            raw.execSQL("INSERT INTO pills (id, name) VALUES (1, 'Vitamin D')")
            raw.execSQL("INSERT INTO pills (id, name) VALUES (2, 'Omega 3')")
            raw.execSQL("INSERT INTO pill_check_ins (id, pillId, timestamp) VALUES (1, 1, '2026-11-22T08:30:00')")
            raw.version = 24
        } finally {
            raw.close()
        }
    }

    @Test
    fun migrate24To25_keepsPillsAndCheckIns_withNullIconAndReminder() = runBlocking {
        createV24WithData()

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(DatabaseMigrations.MIGRATION_24_25, DatabaseMigrations.MIGRATION_25_26, DatabaseMigrations.MIGRATION_26_27)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.pillDao()
            val inserted = dao.insertPill(Pill(name = "New", iconKey = "sun", reminderMinutes = 480))
            val raw = db.openHelper.readableDatabase
            raw.query("SELECT id, name, iconKey, reminderMinutes FROM pills ORDER BY id").use { c ->
                assertEquals(3, c.count)
                c.moveToFirst()
                assertEquals("Vitamin D", c.getString(1))
                assertNull(if (c.isNull(2)) null else c.getString(2))
                assertEquals(true, c.isNull(3))
                c.moveToNext()
                assertEquals("Omega 3", c.getString(1))
                c.moveToNext()
                assertEquals(inserted, c.getLong(0))
                assertEquals("sun", c.getString(2))
                assertEquals(480, c.getInt(3))
            }
            raw.query("SELECT COUNT(*) FROM pill_check_ins").use { c ->
                c.moveToFirst()
                assertEquals(1, c.getInt(0))
            }
        } finally {
            db.close()
        }
    }
}
