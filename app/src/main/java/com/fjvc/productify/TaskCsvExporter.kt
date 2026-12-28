package com.fjvc.productify

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Textos do CSV na língua do telemóvel; vêm dos recursos da app, para o [TaskCsvExporter] não precisar de Context. */
data class CsvLabels(
    val headerStatus: String,
    val headerTitle: String,
    val headerPriority: String,
    val headerCategory: String,
    val headerCreated: String,
    val headerDueDate: String,
    val headerReminder: String,
    val headerCompleted: String,
    val statusPending: String,
    val statusCompleted: String,
    val priorityHigh: String,
    val priorityMedium: String,
    val priorityLow: String,
    val yes: String,
    val no: String
)

/**
 * Exporta as tarefas (por fazer e concluídas) para CSV, para abrir numa folha de cálculo.
 *
 * - Começa com o BOM do UTF-8, para o Excel reconhecer os acentos.
 * - Linhas terminadas em CRLF e campos com o separador, aspas ou quebras de linha entre aspas (RFC 4180).
 * - O separador é configurável: o Excel em português espera ';' (a vírgula é o separador decimal).
 * - Títulos e categorias que comecem por =, +, -, @ (ou tabulação/CR) levam um ' à frente, para a folha de
 *   cálculo não os tratar como fórmulas. As outras colunas são geradas pela app (datas e rótulos).
 */
class TaskCsvExporter(
    private val labels: CsvLabels,
    private val delimiter: Char = ',',
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {

    init {
        require(delimiter != '"' && delimiter != '\n' && delimiter != '\r') { "Invalid CSV delimiter" }
    }

    private val dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(zoneId)
    private val dateTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zoneId)

    fun toCsv(tasks: List<Task>, categories: List<Category>, completedTasks: List<CompletedTask>): String {
        val categoryNames = categories.associate { it.id to it.name }
        val builder = StringBuilder(BOM)
        appendRow(
            builder,
            listOf(
                labels.headerStatus, labels.headerTitle, labels.headerPriority, labels.headerCategory,
                labels.headerCreated, labels.headerDueDate, labels.headerReminder, labels.headerCompleted
            )
        )
        tasks.sortedBy { it.creationDate }.forEach { task ->
            appendRow(
                builder,
                listOf(
                    labels.statusPending,
                    protectFormula(task.title),
                    priorityLabel(task.priority),
                    protectFormula(task.categoryId?.let { categoryNames[it] }.orEmpty()),
                    dateTimeFormat.format(Instant.ofEpochMilli(task.creationDate)),
                    task.dueDate?.let { dateFormat.format(Instant.ofEpochMilli(it)) }.orEmpty(),
                    if (task.hasReminder && task.dueDate != null) labels.yes else labels.no,
                    ""
                )
            )
        }
        completedTasks.sortedByDescending { it.completionDate }.forEach { completed ->
            appendRow(
                builder,
                listOf(
                    labels.statusCompleted,
                    protectFormula(completed.title),
                    "", "", "", "", "",
                    dateTimeFormat.format(Instant.ofEpochMilli(completed.completionDate))
                )
            )
        }
        return builder.toString()
    }

    private fun priorityLabel(priority: Priority) = when (priority) {
        Priority.HIGH -> labels.priorityHigh
        Priority.MEDIUM -> labels.priorityMedium
        Priority.LOW -> labels.priorityLow
    }

    private fun appendRow(builder: StringBuilder, fields: List<String>) {
        fields.forEachIndexed { index, field ->
            if (index > 0) builder.append(delimiter)
            builder.append(escape(field))
        }
        builder.append("\r\n")
    }

    /** Põe o campo entre aspas (e duplica as aspas de dentro) quando tem separador, aspas ou quebras de linha. */
    internal fun escape(field: String): String {
        // Vírgula e ponto e vírgula ficam sempre entre aspas: o ficheiro abre bem seja qual for o separador escolhido.
        val needsQuotes = field.any { it == delimiter || it == ',' || it == ';' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + field.replace("\"", "\"\"") + "\"" else field
    }

    /**
     * Texto escrito pelo utilizador que começa como uma fórmula (=, +, -, @, tabulação ou CR) leva um ' à frente:
     * o Excel e o LibreOffice mostram-no como texto em vez de o calcular (injeção de fórmulas em CSV).
     */
    internal fun protectFormula(text: String): String =
        if (text.isNotEmpty() && text[0] in FORMULA_START) "'$text" else text

    companion object {
        const val BOM = "\uFEFF"
        private val FORMULA_START = setOf('=', '+', '-', '@', '\t', '\r')
    }
}
