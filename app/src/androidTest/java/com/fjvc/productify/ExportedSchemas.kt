package com.fjvc.productify

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/*
 * Databases built from the schemas Room exports to app/schemas (one JSON per version, added to the
 * androidTest assets in build.gradle.kts).
 *
 * This does what Room's MigrationTestHelper does, without room-testing: room-testing 2.8.3 needs
 * kotlinx-serialization 1.8.1, but the app ships 1.7.3 (through lifecycle and navigation), and the
 * instrumented tests run in the app's process, so the helper fails with an AbstractMethodError.
 */

/**
 * Creates the database file [name] exactly as the given [version] of the app left it (tables, indices and
 * Room's identity hash, from `<version>.json`), then lets [populate] insert data, as that version would have.
 */
fun createDatabaseFromExportedSchema(
    context: Context,
    name: String,
    version: Int,
    populate: (SQLiteDatabase) -> Unit = {}
) {
    val schema = readExportedSchema(version)
    val file = context.getDatabasePath(name)
    context.deleteDatabase(name)
    file.parentFile?.mkdirs()

    SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
        val entities = schema.getJSONArray("entities").objects()
        entities.forEach { entity ->
            val table = entity.getString("tableName")
            db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
            entity.optJSONArray("indices")?.objects()?.forEach { index ->
                db.execSQL(index.getString("createSql").replace("\${TABLE_NAME}", table))
            }
        }
        schema.optJSONArray("views")?.objects()?.forEach { view ->
            db.execSQL(view.getString("createSql").replace("\${VIEW_NAME}", view.getString("viewName")))
        }
        // Creates room_master_table with the identity hash of this version, as Room does.
        schema.getJSONArray("setupQueries").strings().forEach(db::execSQL)
        db.version = version
        populate(db)
    }
}

/**
 * Structure of a database file as SQLite reports it: for each table, its columns (name, type, NOT NULL,
 * default value, primary key position), foreign keys and indices. Column order is ignored, as Room
 * ignores it; Room's own tables are left out.
 */
fun describeSchema(file: File): Map<String, Map<String, Any>> =
    SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
        val tables = db.rows(
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table')"
        ).map { it[0]!! }

        tables.sorted().associateWith { table ->
            mapOf(
                // cid, name, type, notnull, dflt_value, pk -> without cid (the position)
                "columns" to db.rows("PRAGMA table_info(`$table`)").map { it.drop(1) }.toSet(),
                // id, seq, table, from, to, on_update, on_delete, match -> without id and seq
                "foreignKeys" to db.rows("PRAGMA foreign_key_list(`$table`)").map { it.drop(2) }.toSet(),
                // index name, unique, and its columns in order
                "indices" to db.rows("PRAGMA index_list(`$table`)").map { index ->
                    val indexName = index[1]!!
                    listOf(indexName, index[2]) + db.rows("PRAGMA index_info(`$indexName`)").map { it[2] }
                }.toSet()
            )
        }
    }

private fun readExportedSchema(version: Int): JSONObject {
    val path = "${AppDatabase::class.java.canonicalName}/$version.json"
    val json = InstrumentationRegistry.getInstrumentation().context.assets.open(path)
        .bufferedReader().use { it.readText() }
    val database = JSONObject(json).getJSONObject("database")
    check(database.getInt("version") == version) { "$path is for version ${database.getInt("version")}" }
    return database
}

private fun SQLiteDatabase.rows(sql: String): List<List<String?>> =
    rawQuery(sql, null).use { cursor ->
        buildList {
            while (cursor.moveToNext()) add((0 until cursor.columnCount).map(cursor::getString))
        }
    }

private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)

private fun JSONArray.strings(): List<String> = (0 until length()).map(::getString)
