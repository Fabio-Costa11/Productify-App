package com.fjvc.productify

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Upgrade of the database from version 3 to 4 (MIGRATION_3_4, new column tasks.hasReminder).
 *
 * The version 3 database is built from the schema Room exported for it (app/schemas/.../3.json, exported
 * from the last commit with version 3), so it is exactly what that version of the app created. It is then
 * opened with the app's migrations (ALL_MIGRATIONS). Room checks the tables against the current entities
 * when it opens the file, and the first test also compares the result with the exported 4.json.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    // Runs Architecture Components tasks synchronously, so LiveData can be observed in the test.
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var migrated: AppDatabase? = null

    @Before
    fun deleteOldFiles() {
        context.deleteDatabase(DB_NAME)
        context.deleteDatabase(EXPECTED_DB_NAME)
    }

    @After
    fun cleanUp() {
        migrated?.close()
        deleteOldFiles()
    }

    @Test
    fun migrate3To4_resultMatchesExportedVersion4Schema() {
        createDatabaseFromExportedSchema(context, DB_NAME, version = 3)
        openWithAppMigrations().openHelper.writableDatabase // runs the migration
        migrated?.close()
        createDatabaseFromExportedSchema(context, EXPECTED_DB_NAME, version = 4)

        val afterMigration = describeSchema(context.getDatabasePath(DB_NAME))
        val expected = describeSchema(context.getDatabasePath(EXPECTED_DB_NAME))

        assertThat(afterMigration.keys).containsExactly("tasks", "categories", "habits", "completed_tasks")
        assertThat(afterMigration).isEqualTo(expected)
    }

    @Test
    fun migrate3To4_keepsTasksAndCategories() {
        createVersion3DatabaseWithData()

        val db = openWithAppMigrations()

        assertThat(db.openHelper.readableDatabase.version).isEqualTo(4)
        assertThat(db.taskDao().getAllTasks().getOrAwaitValue()).containsExactly(
            Task(
                id = "t1", title = "Relatório", priority = Priority.HIGH, categoryId = "c1",
                creationDate = 1_767_225_600_000L, dueDate = 1_767_830_400_000L
            ),
            Task(id = "t2", title = "Compras", priority = Priority.LOW, creationDate = 1_767_312_000_000L)
        )
        assertThat(db.categoryDao().getAllCategories().getOrAwaitValue()).containsExactly(Category(id = "c1", name = "Trabalho"))
    }

    @Test
    fun migrate3To4_existingTasksHaveNoReminder() = runTest {
        createVersion3DatabaseWithData()

        val db = openWithAppMigrations()

        assertThat(db.taskDao().getAllTasks().getOrAwaitValue().map { it.hasReminder }).containsExactly(false, false)
        assertThat(db.taskDao().getTasksWithReminder()).isEmpty()
    }

    @Test
    fun afterMigration_reminderFlagIsSavedAndRead() = runTest {
        createVersion3DatabaseWithData()
        val db = openWithAppMigrations()
        val report = db.taskDao().getTaskById("t1").getOrAwaitValue()

        db.taskDao().update(report.copy(hasReminder = true))

        assertThat(db.taskDao().getTasksWithReminder()).containsExactly(report.copy(hasReminder = true))
    }

    /** Database as version 3 of the app created it (from 3.json), with one category and two tasks. */
    private fun createVersion3DatabaseWithData() {
        createDatabaseFromExportedSchema(context, DB_NAME, version = 3) { db ->
            db.execSQL("INSERT INTO categories (id, name) VALUES ('c1', 'Trabalho')")
            db.execSQL(
                "INSERT INTO tasks (id, title, priority, categoryId, creationDate, dueDate) " +
                    "VALUES ('t1', 'Relatório', 'HIGH', 'c1', 1767225600000, 1767830400000)"
            )
            db.execSQL(
                "INSERT INTO tasks (id, title, priority, categoryId, creationDate, dueDate) " +
                    "VALUES ('t2', 'Compras', 'LOW', NULL, 1767312000000, NULL)"
            )
        }
    }

    /** Opens the file the way the app does (DatabaseModule): Room runs the migrations it needs. */
    private fun openWithAppMigrations(): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
            .addMigrations(*ALL_MIGRATIONS)
            .allowMainThreadQueries() // with the rule above, the test thread counts as "main"
            .build()
            .also { migrated = it }

    private companion object {
        const val DB_NAME = "migration-test.db"
        const val EXPECTED_DB_NAME = "migration-expected.db"
    }
}
