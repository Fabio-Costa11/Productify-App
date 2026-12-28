package com.fjvc.productify

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cópia de segurança e exportação: lê e escreve os ficheiros que o utilizador escolhe
 * (Storage Access Framework, sem permissões) e troca os dados da base de dados.
 * A conversão para JSON e CSV está no [BackupSerializer] e no [TaskCsvExporter], que não usam Context.
 */
@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val reminders: TaskReminders
) {

    private val serializer = BackupSerializer()
    private val backupDao get() = database.backupDao()

    /** Escreve a cópia de segurança (JSON) no ficheiro [uri]. */
    suspend fun exportBackup(uri: Uri) = withContext(Dispatchers.IO) {
        val data = backupDao.snapshot()
        val exportedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString()
        val json = serializer.toJson(data, appVersion(), exportedAt)
        write(uri, json.toByteArray(Charsets.UTF_8))
    }

    /** Exporta as tarefas por fazer e concluídas para CSV no ficheiro [uri]. */
    suspend fun exportTasksCsv(uri: Uri) = withContext(Dispatchers.IO) {
        val data = backupDao.snapshot()
        val csv = TaskCsvExporter(csvLabels(), csvDelimiter()).toCsv(data.tasks, data.categories, data.completedTasks)
        write(uri, csv.toByteArray(Charsets.UTF_8))
    }

    /**
     * Lê e valida a cópia de segurança em [uri], sem mexer na base de dados.
     * @throws BackupException se o ficheiro não for uma cópia válida
     * @throws IOException se não for possível ler o ficheiro
     */
    suspend fun readBackup(uri: Uri): BackupFile = withContext(Dispatchers.IO) {
        val bytes = read(uri)
        serializer.fromJson(bytes.toString(Charsets.UTF_8))
    }

    /**
     * Substitui todos os dados pelos da cópia, numa transação (ou entra tudo ou fica tudo como estava),
     * e depois troca os lembretes: cancela os das tarefas antigas e agenda os das novas que ainda não passaram.
     */
    suspend fun importBackup(backup: BackupFile) = withContext(Dispatchers.IO) {
        val oldTasks = backupDao.getAllTasksOnce()
        backupDao.replaceAll(backup.data)
        oldTasks.forEach(reminders::cancel)
        // A mesma regra de depois de reiniciar o telemóvel: só os lembretes que ainda estão por chegar.
        reminders.rescheduleAfterBoot(backup.data.tasks, System.currentTimeMillis())
    }

    private fun write(uri: Uri, bytes: ByteArray) {
        val resolver = context.contentResolver
        // "wt" apaga o que o ficheiro tivesse; alguns fornecedores só aceitam "w" (o ficheiro acabou de ser criado, está vazio).
        val output = try {
            resolver.openOutputStream(uri, "wt")
        } catch (e: FileNotFoundException) {
            resolver.openOutputStream(uri, "w")
        } catch (e: IllegalArgumentException) {
            resolver.openOutputStream(uri, "w")
        } ?: throw IOException("Cannot open $uri for writing")
        output.use { it.write(bytes) }
    }

    private fun read(uri: Uri): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Cannot open $uri for reading")
        return input.use { stream ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8 * 1024)
            while (true) {
                val count = stream.read(chunk)
                if (count < 0) break
                buffer.write(chunk, 0, count)
                // Uma cópia real tem poucos KB; isto evita ficar sem memória se for escolhido um ficheiro enorme.
                if (buffer.size() > MAX_BACKUP_BYTES) throw BackupException.Invalid("File too large")
            }
            buffer.toByteArray()
        }
    }

    private fun appVersion(): String? = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    } catch (e: Exception) {
        null
    }

    /** O Excel usa ';' como separador nas línguas em que a vírgula é o separador decimal (como o português). */
    private fun csvDelimiter(): Char =
        if (DecimalFormatSymbols.getInstance().decimalSeparator == ',') ';' else ','

    private fun csvLabels() = CsvLabels(
        headerStatus = context.getString(R.string.csv_header_status),
        headerTitle = context.getString(R.string.csv_header_title),
        headerPriority = context.getString(R.string.csv_header_priority),
        headerCategory = context.getString(R.string.csv_header_category),
        headerCreated = context.getString(R.string.csv_header_created),
        headerDueDate = context.getString(R.string.csv_header_due_date),
        headerReminder = context.getString(R.string.csv_header_reminder),
        headerCompleted = context.getString(R.string.csv_header_completed),
        statusPending = context.getString(R.string.csv_status_pending),
        statusCompleted = context.getString(R.string.csv_status_completed),
        priorityHigh = context.getString(R.string.priority_high),
        priorityMedium = context.getString(R.string.priority_medium),
        priorityLow = context.getString(R.string.priority_low),
        yes = context.getString(R.string.csv_yes),
        no = context.getString(R.string.csv_no)
    )

    private companion object {
        const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
    }
}
