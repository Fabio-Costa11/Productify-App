package com.fjvc.productify

import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
 * Each test creates a database file exactly as version 3 of the app left it, with data, and opens it
 * with the app's migrations (ALL_MIGRATIONS). After migrating, Room checks that the tables match the
 * current entities and throws if they do not, so a wrong migration fails here.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    // Runs Architecture Components tasks synchronously, so LiveData can be observed in the test.
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var migrated: AppDatabase? = null

    @Before
    fun deleteOldFile() {
        context.deleteDatabase(DB_NAME)
    }

    @After
    fun cleanUp() {
        migrated?.close()
        context.deleteDatabase(DB_NAME)
    }

    @Test
    fun migrate3To4_keepsTasksAndCategories() {
        createVersion3Database()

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
        createVersion3Database()

        val db = openWithAppMigrations()

        assertThat(db.taskDao().getAllTasks().getOrAwaitValue().map { it.hasReminder }).containsExactly(false, false)
        assertThat(db.taskDao().getTasksWithReminder()).isEmpty()
    }

    @Test
    fun afterMigration_reminderFlagIsSavedAndRead() = runTest {
        createVersion3Database()
        val db = openWithAppMigrations()
        val report = db.taskDao().getTaskById("t1").getOrAwaitValue()

        db.taskDao().update(report.copy(hasReminder = true))

        assertThat(db.taskDao().getTasksWithReminder()).containsExactly(report.copy(hasReminder = true))
    }

    /** Database file as version 3 of the app created it, with one category and two tasks. */
    private fun createVersion3Database() {
        val file = context.getDatabasePath(DB_NAME)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            VERSION_3_SCHEMA.forEach(db::execSQL)
            db.execSQL("INSERT INTO categories (id, name) VALUES ('c1', 'Trabalho')")
            db.execSQL(
                "INSERT INTO tasks (id, title, priority, categoryId, creationDate, dueDate) " +
                    "VALUES ('t1', 'Relatório', 'HIGH', 'c1', 1767225600000, 1767830400000)"
            )
            db.execSQL(
                "INSERT INTO tasks (id, title, priority, categoryId, creationDate, dueDate) " +
                    "VALUES ('t2', 'Compras', 'LOW', NULL, 1767312000000, NULL)"
            )
            db.version = 3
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

        /** Copied from the code Room generated for version 3 (AppDatabase_Impl.createAllTables). */
        val VERSION_3_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `tasks` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `priority` TEXT NOT NULL, " +
                "`categoryId` TEXT, `creationDate` INTEGER NOT NULL, `dueDate` INTEGER, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_tasks_categoryId` ON `tasks` (`categoryId`)",
            "CREATE TABLE IF NOT EXISTS `categories` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `habits` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `checkIns` TEXT NOT NULL, " +
                "`type` TEXT NOT NULL, `frequency` TEXT NOT NULL, `goal` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `completed_tasks` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                "`completionDate` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '95c6ff955b97dde071056cf768d30152')"
        )
    }
}
