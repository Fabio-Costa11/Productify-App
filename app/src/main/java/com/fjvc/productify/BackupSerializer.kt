package com.fjvc.productify

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive

/** Todos os dados da app, tal como estão na base de dados. */
data class BackupData(
    val tasks: List<Task>,
    val categories: List<Category>,
    val habits: List<Habit>,
    val completedTasks: List<CompletedTask>
)

/** Uma cópia de segurança lida de um ficheiro e já validada. */
data class BackupFile(
    val formatVersion: Int,
    val appVersion: String?,
    val exportedAt: String?,
    val data: BackupData
)

/** Erros ao ler uma cópia de segurança; o ecrã mostra uma mensagem diferente para cada um. */
sealed class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** Não é JSON, ou é JSON mas não tem a forma de uma cópia do Productify. */
    class Invalid(message: String, cause: Throwable? = null) : BackupException(message, cause)

    /** Cópia feita por uma versão mais recente da app, com um formato que esta versão não conhece. */
    class UnsupportedVersion(val version: Int) : BackupException("Unsupported backup formatVersion $version")
}

/**
 * Converte os dados da app para o JSON da cópia de segurança e de volta.
 *
 * Não usa Context nem nada do Android, para poder ser testada na JVM. O JSON é escrito e lido campo a
 * campo (sem reflexão do Gson): os nomes no ficheiro não dependem dos nomes das propriedades no código,
 * e cada campo é validado ao importar, para um ficheiro estragado nunca chegar à base de dados.
 */
class BackupSerializer {

    private val gson = GsonBuilder().serializeNulls().setPrettyPrinting().create()

    fun toJson(data: BackupData, appVersion: String?, exportedAt: String): String {
        val root = JsonObject().apply {
            addProperty(KEY_FORMAT_VERSION, FORMAT_VERSION)
            addProperty(KEY_APP_VERSION, appVersion)
            addProperty(KEY_EXPORTED_AT, exportedAt)
            add(KEY_CATEGORIES, JsonArray().apply { data.categories.forEach { add(categoryToJson(it)) } })
            add(KEY_TASKS, JsonArray().apply { data.tasks.forEach { add(taskToJson(it)) } })
            add(KEY_HABITS, JsonArray().apply { data.habits.forEach { add(habitToJson(it)) } })
            add(KEY_COMPLETED_TASKS, JsonArray().apply { data.completedTasks.forEach { add(completedTaskToJson(it)) } })
        }
        return gson.toJson(root)
    }

    /**
     * Lê e valida uma cópia de segurança.
     * @throws BackupException.Invalid se o texto não for uma cópia válida
     * @throws BackupException.UnsupportedVersion se o formatVersion for de uma versão mais recente
     */
    fun fromJson(json: String): BackupFile {
        val root = try {
            JsonParser.parseString(json.removePrefix(BOM))
        } catch (e: JsonParseException) {
            throw BackupException.Invalid("Not valid JSON", e)
        }
        if (!root.isJsonObject) throw BackupException.Invalid("The root is not a JSON object")
        val obj = root.asJsonObject

        val versionElement = obj.get(KEY_FORMAT_VERSION)
            ?: throw BackupException.Invalid("Missing $KEY_FORMAT_VERSION")
        val version = versionElement.intOrNull()
            ?: throw BackupException.Invalid("$KEY_FORMAT_VERSION is not an integer")
        if (version > FORMAT_VERSION) throw BackupException.UnsupportedVersion(version)
        if (version < 1) throw BackupException.Invalid("Unknown $KEY_FORMAT_VERSION $version")

        val categories = obj.array(KEY_CATEGORIES).mapObjects(KEY_CATEGORIES) { categoryFromJson(it) }
        val categoryIds = categories.map { it.id }.toSet()
        val tasks = obj.array(KEY_TASKS).mapObjects(KEY_TASKS) { taskFromJson(it) }
            // Uma categoria que não está no ficheiro não existe depois de importar: a tarefa fica sem categoria,
            // como acontece quando se apaga uma categoria na app (ON DELETE SET NULL).
            .map { task -> if (task.categoryId != null && task.categoryId !in categoryIds) task.copy(categoryId = null) else task }
        val habits = obj.array(KEY_HABITS).mapObjects(KEY_HABITS) { habitFromJson(it) }
        val completedTasks = obj.array(KEY_COMPLETED_TASKS).mapObjects(KEY_COMPLETED_TASKS) { completedTaskFromJson(it) }

        requireUniqueIds(KEY_CATEGORIES, categories.map { it.id })
        requireUniqueIds(KEY_TASKS, tasks.map { it.id })
        requireUniqueIds(KEY_HABITS, habits.map { it.id })
        requireUniqueIds(KEY_COMPLETED_TASKS, completedTasks.map { it.id })

        return BackupFile(
            formatVersion = version,
            appVersion = obj.optionalString(KEY_APP_VERSION),
            exportedAt = obj.optionalString(KEY_EXPORTED_AT),
            data = BackupData(tasks, categories, habits, completedTasks)
        )
    }

    // --- Escrita ---

    private fun categoryToJson(category: Category) = JsonObject().apply {
        addProperty("id", category.id)
        addProperty("name", category.name)
    }

    private fun taskToJson(task: Task) = JsonObject().apply {
        addProperty("id", task.id)
        addProperty("title", task.title)
        addProperty("priority", task.priority.name)
        addProperty("categoryId", task.categoryId)
        addProperty("creationDate", task.creationDate)
        addProperty("dueDate", task.dueDate)
        addProperty("hasReminder", task.hasReminder)
    }

    private fun habitToJson(habit: Habit) = JsonObject().apply {
        addProperty("id", habit.id)
        addProperty("name", habit.name)
        addProperty("type", habit.type.name)
        addProperty("frequency", habit.frequency.name)
        addProperty("goal", habit.goal)
        add("checkIns", JsonArray().apply { habit.checkIns.forEach { add(it) } })
    }

    private fun completedTaskToJson(completedTask: CompletedTask) = JsonObject().apply {
        addProperty("id", completedTask.id)
        addProperty("title", completedTask.title)
        addProperty("completionDate", completedTask.completionDate)
    }

    // --- Leitura ---

    private fun categoryFromJson(obj: JsonObject) = Category(
        id = obj.requiredString("id"),
        name = obj.requiredString("name")
    )

    private fun taskFromJson(obj: JsonObject) = Task(
        id = obj.requiredString("id"),
        title = obj.requiredString("title"),
        priority = obj.requiredEnum("priority") { Priority.valueOf(it) },
        categoryId = obj.optionalString("categoryId"),
        creationDate = obj.requiredLong("creationDate"),
        dueDate = obj.optionalLong("dueDate"),
        hasReminder = obj.optionalBoolean("hasReminder") ?: false
    )

    private fun habitFromJson(obj: JsonObject) = Habit(
        id = obj.requiredString("id"),
        name = obj.requiredString("name"),
        checkIns = obj.array("checkIns").map { element ->
            element.longOrNull() ?: throw BackupException.Invalid("checkIns must contain only numbers")
        },
        type = obj.requiredEnum("type") { HabitType.valueOf(it) },
        frequency = obj.requiredEnum("frequency") { HabitFrequency.valueOf(it) },
        // Um objetivo abaixo de 1 (ficheiro editado à mão ou estragado) passa a 1, o mínimo que a app permite.
        goal = (obj.get("goal")?.intOrNull() ?: throw BackupException.Invalid("goal must be an integer")).coerceAtLeast(1)
    )

    private fun completedTaskFromJson(obj: JsonObject) = CompletedTask(
        id = obj.requiredString("id"),
        title = obj.requiredString("title"),
        completionDate = obj.requiredLong("completionDate")
    )

    private fun requireUniqueIds(list: String, ids: List<String>) {
        if (ids.size != ids.toSet().size) throw BackupException.Invalid("Duplicate ids in $list")
    }

    private fun JsonObject.array(key: String): JsonArray {
        val element = get(key)
        if (element == null || !element.isJsonArray) throw BackupException.Invalid("$key must be a list")
        return element.asJsonArray
    }

    private fun <T> JsonArray.mapObjects(list: String, transform: (JsonObject) -> T): List<T> = map { element ->
        if (!element.isJsonObject) throw BackupException.Invalid("$list must contain only objects")
        transform(element.asJsonObject)
    }

    private fun JsonObject.requiredString(key: String): String =
        optionalString(key) ?: throw BackupException.Invalid("$key must be text")

    private fun JsonObject.optionalString(key: String): String? {
        val element = get(key)
        if (element == null || element.isJsonNull) return null
        if (element.isJsonPrimitive && element.asJsonPrimitive.isString) return element.asString
        throw BackupException.Invalid("$key must be text")
    }

    private fun JsonObject.requiredLong(key: String): Long =
        get(key)?.longOrNull() ?: throw BackupException.Invalid("$key must be a whole number")

    private fun JsonObject.optionalLong(key: String): Long? {
        val element = get(key)
        if (element == null || element.isJsonNull) return null
        return element.longOrNull() ?: throw BackupException.Invalid("$key must be a whole number")
    }

    private fun JsonObject.optionalBoolean(key: String): Boolean? {
        val element = get(key)
        if (element == null || element.isJsonNull) return null
        if (element.isJsonPrimitive && element.asJsonPrimitive.isBoolean) return element.asBoolean
        throw BackupException.Invalid("$key must be true or false")
    }

    private fun <E> JsonObject.requiredEnum(key: String, valueOf: (String) -> E): E {
        val name = requiredString(key)
        return try {
            valueOf(name)
        } catch (e: IllegalArgumentException) {
            throw BackupException.Invalid("Unknown $key '$name'", e)
        }
    }

    /** O número inteiro em [this], ou null se não for um número inteiro que caiba num Long. */
    private fun JsonElement.longOrNull(): Long? {
        if (!isJsonPrimitive) return null
        val primitive: JsonPrimitive = asJsonPrimitive
        if (!primitive.isNumber) return null
        return primitive.asBigDecimal.let { number ->
            try {
                number.longValueExact()
            } catch (e: ArithmeticException) {
                null // tem casas decimais ou é grande demais
            }
        }
    }

    private fun JsonElement.intOrNull(): Int? =
        longOrNull()?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

    companion object {
        /** Versão do formato do ficheiro. Sobe quando o formato mudar de forma que versões antigas não o leiam bem. */
        const val FORMAT_VERSION = 1

        private const val BOM = "\uFEFF"
        private const val KEY_FORMAT_VERSION = "formatVersion"
        private const val KEY_APP_VERSION = "appVersion"
        private const val KEY_EXPORTED_AT = "exportedAt"
        private const val KEY_CATEGORIES = "categories"
        private const val KEY_TASKS = "tasks"
        private const val KEY_HABITS = "habits"
        private const val KEY_COMPLETED_TASKS = "completedTasks"
    }
}
