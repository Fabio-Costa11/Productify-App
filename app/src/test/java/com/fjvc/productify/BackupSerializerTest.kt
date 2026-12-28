package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import com.google.gson.JsonParser
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Backup file (BackupSerializer): what is exported comes back the same when imported,
 * and files that are not a valid Productify backup are rejected before touching the database.
 */
class BackupSerializerTest {

    private val serializer = BackupSerializer()

    private val work = Category(id = "c1", name = "Trabalho")
    private val home = Category(id = "c2", name = "Casa, \"jardim\" e ç")

    private val data = BackupData(
        categories = listOf(work, home),
        tasks = listOf(
            Task(
                id = "t1", title = "Enviar fatura", priority = Priority.HIGH, categoryId = "c1",
                creationDate = 1_767_225_600_000L, dueDate = 1_767_398_400_000L, hasReminder = true
            ),
            Task(id = "t2", title = "Linha 1\nLinha 2", priority = Priority.LOW, creationDate = 1_767_312_000_000L)
        ),
        habits = listOf(
            Habit(id = "h1", name = "Beber água", checkIns = listOf(1_767_225_600_000L, 1_767_229_200_000L),
                type = HabitType.QUANTITATIVE, frequency = HabitFrequency.DAILY, goal = 8),
            Habit(id = "h2", name = "Ler", frequency = HabitFrequency.WEEKLY)
        ),
        completedTasks = listOf(CompletedTask(id = "d1", title = "Pagar renda", completionDate = 1_767_139_200_000L))
    )

    @Test
    fun roundTrip_returnsTheSameData() {
        val json = serializer.toJson(data, appVersion = "1.0.2", exportedAt = "2026-12-28T10:00:00Z")

        val backup = serializer.fromJson(json)

        assertThat(backup.data).isEqualTo(data)
        assertThat(backup.formatVersion).isEqualTo(1)
        assertThat(backup.appVersion).isEqualTo("1.0.2")
        assertThat(backup.exportedAt).isEqualTo("2026-12-28T10:00:00Z")
    }

    @Test
    fun roundTrip_emptyDatabase() {
        val empty = BackupData(emptyList(), emptyList(), emptyList(), emptyList())

        assertThat(serializer.fromJson(serializer.toJson(empty, null, "2026-12-28T10:00:00Z")).data).isEqualTo(empty)
    }

    @Test
    fun toJson_hasFormatVersionMetadataAndAllLists() {
        val root = JsonParser.parseString(serializer.toJson(data, "1.0.2", "2026-12-28T10:00:00Z")).asJsonObject

        assertThat(root.get("formatVersion").asInt).isEqualTo(BackupSerializer.FORMAT_VERSION)
        assertThat(root.get("appVersion").asString).isEqualTo("1.0.2")
        assertThat(root.get("exportedAt").asString).isEqualTo("2026-12-28T10:00:00Z")
        assertThat(root.getAsJsonArray("tasks").size()).isEqualTo(2)
        assertThat(root.getAsJsonArray("categories").size()).isEqualTo(2)
        assertThat(root.getAsJsonArray("habits").size()).isEqualTo(2)
        assertThat(root.getAsJsonArray("completedTasks").size()).isEqualTo(1)
        assertThat(root.getAsJsonArray("habits")[0].asJsonObject.getAsJsonArray("checkIns").size()).isEqualTo(2)
    }

    @Test
    fun fromJson_acceptsFileStartingWithUtf8Bom() {
        val json = "\uFEFF" + serializer.toJson(data, "1.0.2", "2026-12-28T10:00:00Z")

        assertThat(serializer.fromJson(json).data).isEqualTo(data)
    }

    @Test
    fun fromJson_notJson_isRejected() {
        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson("isto não é json {") }
        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson("") }
        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson("[1, 2, 3]") }
        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson("{\"formatVersion\": 1, \"tasks\": [") }
    }

    @Test
    fun fromJson_otherJson_withoutFormatVersion_isRejected() {
        assertThrows(BackupException.Invalid::class.java) {
            serializer.fromJson("""{"tasks": [], "categories": [], "habits": [], "completedTasks": []}""")
        }
    }

    @Test
    fun fromJson_newerFormatVersion_isRejectedAsUnsupported() {
        val json = """{"formatVersion": 2, "tasks": [], "categories": [], "habits": [], "completedTasks": []}"""

        val error = assertThrows(BackupException.UnsupportedVersion::class.java) { serializer.fromJson(json) }

        assertThat(error.version).isEqualTo(2)
    }

    @Test
    fun fromJson_zeroOrTextFormatVersion_isRejected() {
        assertThrows(BackupException.Invalid::class.java) {
            serializer.fromJson("""{"formatVersion": 0, "tasks": [], "categories": [], "habits": [], "completedTasks": []}""")
        }
        assertThrows(BackupException.Invalid::class.java) {
            serializer.fromJson("""{"formatVersion": "1", "tasks": [], "categories": [], "habits": [], "completedTasks": []}""")
        }
        assertThrows(BackupException.Invalid::class.java) {
            serializer.fromJson("""{"formatVersion": 1.5, "tasks": [], "categories": [], "habits": [], "completedTasks": []}""")
        }
    }

    @Test
    fun fromJson_missingList_isRejected() {
        assertThrows(BackupException.Invalid::class.java) {
            serializer.fromJson("""{"formatVersion": 1, "tasks": [], "categories": [], "habits": []}""")
        }
    }

    @Test
    fun fromJson_taskWithMissingTitle_isRejected() {
        val json = """{"formatVersion": 1, "categories": [], "habits": [], "completedTasks": [],
            "tasks": [{"id": "t1", "priority": "HIGH", "creationDate": 1}]}"""

        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson(json) }
    }

    @Test
    fun fromJson_unknownPriority_isRejected() {
        val json = """{"formatVersion": 1, "categories": [], "habits": [], "completedTasks": [],
            "tasks": [{"id": "t1", "title": "x", "priority": "URGENT", "creationDate": 1}]}"""

        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson(json) }
    }

    @Test
    fun fromJson_checkInThatIsNotANumber_isRejected() {
        val json = """{"formatVersion": 1, "categories": [], "tasks": [], "completedTasks": [],
            "habits": [{"id": "h1", "name": "Ler", "type": "YES_NO", "frequency": "DAILY", "goal": 1, "checkIns": ["ontem"]}]}"""

        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson(json) }
    }

    @Test
    fun fromJson_goalBelowOne_isCorrectedToOne() {
        val json = """{"formatVersion": 1, "categories": [], "tasks": [], "completedTasks": [],
            "habits": [
                {"id": "h1", "name": "Água", "type": "QUANTITATIVE", "frequency": "DAILY", "goal": 0, "checkIns": []},
                {"id": "h2", "name": "Passos", "type": "QUANTITATIVE", "frequency": "WEEKLY", "goal": -5, "checkIns": []},
                {"id": "h3", "name": "Ler", "type": "QUANTITATIVE", "frequency": "DAILY", "goal": 3, "checkIns": []}
            ]}"""

        val goals = serializer.fromJson(json).data.habits.associate { it.id to it.goal }

        assertThat(goals).containsExactly("h1", 1, "h2", 1, "h3", 3)
    }

    @Test
    fun fromJson_goalNotANumber_isRejected() {
        val json = """{"formatVersion": 1, "categories": [], "tasks": [], "completedTasks": [],
            "habits": [{"id": "h1", "name": "Ler", "type": "YES_NO", "frequency": "DAILY", "goal": "muito", "checkIns": []}]}"""

        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson(json) }
    }

    @Test
    fun fromJson_duplicateIds_isRejected() {
        val json = """{"formatVersion": 1, "tasks": [], "habits": [], "completedTasks": [],
            "categories": [{"id": "c1", "name": "A"}, {"id": "c1", "name": "B"}]}"""

        assertThrows(BackupException.Invalid::class.java) { serializer.fromJson(json) }
    }

    @Test
    fun fromJson_taskWithCategoryNotInFile_losesTheCategory() {
        val json = """{"formatVersion": 1, "categories": [], "habits": [], "completedTasks": [],
            "tasks": [{"id": "t1", "title": "x", "priority": "MEDIUM", "categoryId": "gone", "creationDate": 5}]}"""

        val task = serializer.fromJson(json).data.tasks.single()

        assertThat(task.categoryId).isNull()
    }

    @Test
    fun fromJson_optionalTaskFieldsMissing_useDefaults() {
        val json = """{"formatVersion": 1, "categories": [], "habits": [], "completedTasks": [],
            "tasks": [{"id": "t1", "title": "x", "priority": "MEDIUM", "creationDate": 5}]}"""

        val task = serializer.fromJson(json).data.tasks.single()

        assertThat(task).isEqualTo(Task(id = "t1", title = "x", priority = Priority.MEDIUM, creationDate = 5))
    }
}
