package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.ZoneId

/**
 * Tasks CSV (TaskCsvExporter): UTF-8 BOM for Excel, header, one line per task,
 * and fields with commas, quotes or line breaks escaped as in RFC 4180. Fixed time zone (Lisbon).
 */
class TaskCsvExporterTest {

    private val labels = CsvLabels(
        headerStatus = "Estado", headerTitle = "Tarefa", headerPriority = "Prioridade", headerCategory = "Categoria",
        headerCreated = "Criada em", headerDueDate = "Prazo", headerReminder = "Lembrete", headerCompleted = "Concluída em",
        statusPending = "Por fazer", statusCompleted = "Concluída",
        priorityHigh = "Alta", priorityMedium = "Média", priorityLow = "Baixa",
        yes = "Sim", no = "Não"
    )
    private val lisbon = ZoneId.of("Europe/Lisbon")
    private val exporter = TaskCsvExporter(labels, delimiter = ',', zoneId = lisbon)

    private val header = "Estado,Tarefa,Prioridade,Categoria,Criada em,Prazo,Lembrete,Concluída em"

    // 2026-01-01T10:30:00Z = 10:30 in Lisbon (winter time)
    private val created = 1_767_263_400_000L
    // 2026-01-03T00:00:00Z
    private val due = 1_767_398_400_000L

    @Test
    fun startsWithUtf8BomAndHeader() {
        val csv = exporter.toCsv(emptyList(), emptyList(), emptyList())

        assertThat(csv).isEqualTo("\uFEFF$header\r\n")
    }

    @Test
    fun simpleTask_oneLineWithLabelsAndDates() {
        val task = Task(id = "t1", title = "Enviar fatura", priority = Priority.HIGH, categoryId = "c1",
            creationDate = created, dueDate = due, hasReminder = true)

        val csv = exporter.toCsv(listOf(task), listOf(Category("c1", "Trabalho")), emptyList())

        assertThat(csv.lines()[1]).isEqualTo("Por fazer,Enviar fatura,Alta,Trabalho,2026-01-01 10:30,2026-01-03,Sim,")
    }

    @Test
    fun completedTask_hasStatusAndCompletionDate() {
        val csv = exporter.toCsv(emptyList(), emptyList(), listOf(CompletedTask("d1", "Pagar renda", created)))

        assertThat(csv.lines()[1]).isEqualTo("Concluída,Pagar renda,,,,,,2026-01-01 10:30")
    }

    @Test
    fun fieldsWithCommasQuotesAndLineBreaks_areEscaped() {
        val task = Task(id = "t1", title = "Comprar pão, leite e \"queijo\"\nno mercado", priority = Priority.LOW,
            categoryId = "c1", creationDate = created)

        val csv = exporter.toCsv(listOf(task), listOf(Category("c1", "Casa; jardim")), emptyList())

        assertThat(csv).isEqualTo(
            "\uFEFF$header\r\n" +
                "Por fazer,\"Comprar pão, leite e \"\"queijo\"\"\nno mercado\",Baixa,\"Casa; jardim\",2026-01-01 10:30,,Não,\r\n"
        )
    }

    @Test
    fun titlesAndCategoriesStartingLikeFormulas_getAnApostrophe() {
        val tasks = listOf(
            Task(id = "t1", title = "=HYPERLINK(\"http://x\")", priority = Priority.HIGH, categoryId = "c1", creationDate = created),
            Task(id = "t2", title = "+351 912", priority = Priority.HIGH, creationDate = created + 1),
            Task(id = "t3", title = "-5 kg", priority = Priority.HIGH, creationDate = created + 2),
            Task(id = "t4", title = "@reunião", priority = Priority.HIGH, creationDate = created + 3)
        )
        val completed = listOf(CompletedTask("d1", "=1+1", created))

        val lines = exporter.toCsv(tasks, listOf(Category("c1", "@casa")), completed).lines()

        // the title with quotes is also quoted (RFC 4180); the apostrophe goes inside the quotes
        assertThat(lines[1]).isEqualTo("Por fazer,\"'=HYPERLINK(\"\"http://x\"\")\",Alta,'@casa,2026-01-01 10:30,,Não,")
        assertThat(lines[2]).startsWith("Por fazer,'+351 912,")
        assertThat(lines[3]).startsWith("Por fazer,'-5 kg,")
        assertThat(lines[4]).startsWith("Por fazer,'@reunião,")
        assertThat(lines[5]).isEqualTo("Concluída,'=1+1,,,,,,2026-01-01 10:30")
    }

    @Test
    fun protectFormula_leavesOtherTextAndFormulaSignsInTheMiddleUnchanged() {
        assertThat(exporter.protectFormula("Pagar 50 = renda")).isEqualTo("Pagar 50 = renda")
        assertThat(exporter.protectFormula("email@exemplo.pt")).isEqualTo("email@exemplo.pt")
        assertThat(exporter.protectFormula("")).isEqualTo("")
        assertThat(exporter.protectFormula("\tx")).isEqualTo("'\tx")
    }

    @Test
    fun escape_plainFieldIsUnchanged() {
        assertThat(exporter.escape("Ler 10 páginas")).isEqualTo("Ler 10 páginas")
        assertThat(exporter.escape("")).isEqualTo("")
    }

    @Test
    fun escape_carriageReturnAndQuotes() {
        assertThat(exporter.escape("a\r\nb")).isEqualTo("\"a\r\nb\"")
        assertThat(exporter.escape("diz \"olá\"")).isEqualTo("\"diz \"\"olá\"\"\"")
    }

    @Test
    fun semicolonDelimiter_forPortugueseExcel() {
        val semicolon = TaskCsvExporter(labels, delimiter = ';', zoneId = lisbon)
        val task = Task(id = "t1", title = "a, b", priority = Priority.MEDIUM, creationDate = created)

        val csv = semicolon.toCsv(listOf(task), emptyList(), emptyList())

        assertThat(csv.lines()[0]).isEqualTo("\uFEFF" + header.replace(',', ';'))
        assertThat(csv.lines()[1]).isEqualTo("Por fazer;\"a, b\";Média;;2026-01-01 10:30;;Não;")
    }

    @Test
    fun taskWithReminderButNoDueDate_showsNo() {
        val task = Task(id = "t1", title = "x", priority = Priority.MEDIUM, creationDate = created, hasReminder = true)

        assertThat(exporter.toCsv(listOf(task), emptyList(), emptyList()).lines()[1]).endsWith(",Não,")
    }
}
