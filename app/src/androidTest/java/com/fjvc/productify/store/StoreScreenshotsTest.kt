package com.fjvc.productify.store

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.fjvc.productify.ALL_MIGRATIONS
import com.fjvc.productify.AppDatabase
import com.fjvc.productify.Category
import com.fjvc.productify.CompletedTask
import com.fjvc.productify.Habit
import com.fjvc.productify.HabitFrequency
import com.fjvc.productify.HabitType
import com.fjvc.productify.MainActivity
import com.fjvc.productify.Priority
import com.fjvc.productify.R
import com.fjvc.productify.Task
import com.fjvc.productify.TimerActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Gera as capturas de ecrã da ficha da Play Store com dados de demonstração.
 *
 * Não corre no CI normal: só com o argumento `storeScreenshots=true`, que o workflow
 * "Capturas para a loja" passa. APAGA os dados da app no dispositivo onde corre.
 * Argumentos: `storeLocale` (pt-PT ou en-US). As imagens ficam em
 * files/store-screenshots/<locale>/ na pasta externa da app, de onde o workflow as copia.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshotsTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val args = InstrumentationRegistry.getArguments()
    private val locale = args.getString("storeLocale") ?: "pt-PT"
    private val pt = locale.startsWith("pt")
    private lateinit var outDir: File

    @Before
    fun setUp() {
        assumeTrue("Só corre com storeScreenshots=true", args.getString("storeScreenshots") == "true")

        outDir = File(context.getExternalFilesDir(null), "store-screenshots/$locale").apply {
            deleteRecursively(); mkdirs()
        }
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName, Manifest.permission.POST_NOTIFICATIONS
            )
        }
        instrumentation.runOnMainSync {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(locale))
        }
        StoreScreenshotPrefs.prepare(context)
        seedDemoData()
    }

    @Test
    fun captureStoreScreens() {
        ActivityScenario.launch(MainActivity::class.java).use {
            settle()
            capture("1-tarefas")

            onView(withId(R.id.navigation_habits)).perform(click())
            settle()
            capture("2-habitos")

            onView(withId(R.id.navigation_stats)).perform(click())
            settle(2500) // animação do gráfico
            capture("3-estatisticas")
        }

        val timerIntent = Intent(context, TimerActivity::class.java)
            .putExtra(TimerActivity.EXTRA_TASK_TITLE, t("Preparar a apresentação", "Prepare the presentation"))
        ActivityScenario.launch<TimerActivity>(timerIntent).use {
            settle()
            capture("4-foco")
        }
    }

    private fun t(ptText: String, enText: String) = if (pt) ptText else enText

    private fun settle(millis: Long = 1200) {
        instrumentation.waitForIdleSync()
        Thread.sleep(millis)
        instrumentation.waitForIdleSync()
    }

    private fun capture(name: String) {
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
            ?: error("Não foi possível tirar a captura $name")
        File(outDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun seedDemoData() = runBlocking {
        val db = Room.databaseBuilder(context, AppDatabase::class.java, "productify_database")
            .addMigrations(*ALL_MIGRATIONS)
            .build()
        try {
            db.clearAllTables()
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            fun at(day: LocalDate, hour: Int = 9) =
                day.atTime(LocalTime.of(hour, 0)).atZone(zone).toInstant().toEpochMilli()

            val work = Category(name = t("Trabalho", "Work"))
            val personal = Category(name = t("Pessoal", "Personal"))
            val study = Category(name = t("Estudos", "Study"))
            listOf(work, personal, study).forEach { db.categoryDao().insert(it) }

            val tasks = listOf(
                Task(title = t("Preparar a apresentação", "Prepare the presentation"), priority = Priority.HIGH,
                    categoryId = work.id, dueDate = at(today, 15), hasReminder = true),
                Task(title = t("Responder aos emails do cliente", "Reply to client emails"), priority = Priority.HIGH,
                    categoryId = work.id, dueDate = at(today, 11)),
                Task(title = t("Rever o capítulo 3", "Review chapter 3"), priority = Priority.MEDIUM,
                    categoryId = study.id, dueDate = at(today.plusDays(1))),
                Task(title = t("Marcar consulta no dentista", "Book a dentist appointment"), priority = Priority.MEDIUM,
                    categoryId = personal.id, dueDate = at(today.plusDays(2))),
                Task(title = t("Comprar fruta e legumes", "Buy fruit and vegetables"), priority = Priority.LOW,
                    categoryId = personal.id),
                Task(title = t("Organizar fotografias", "Organise photos"), priority = Priority.LOW,
                    categoryId = personal.id),
            )
            tasks.forEach { db.taskDao().insert(it) }

            // Tarefas concluídas nos últimos 7 dias, para o gráfico das estatísticas.
            val perDay = listOf(3, 5, 2, 6, 4, 7, 3)
            perDay.forEachIndexed { i, count ->
                val day = today.minusDays((perDay.size - 1 - i).toLong())
                repeat(count) { n ->
                    db.completedTaskDao().insert(
                        CompletedTask(title = t("Tarefa concluída", "Completed task") + " ${n + 1}",
                            completionDate = at(day, 10 + n))
                    )
                }
            }

            fun daily(days: Int, skip: Set<Int> = emptySet(), times: Int = 1) =
                (1..days).filterNot { it in skip }.flatMap { ago ->
                    List(times) { k -> at(today.minusDays(ago.toLong()), 8 + k) }
                }

            val habits = listOf(
                Habit(name = t("Beber 2 litros de água", "Drink 2 litres of water"), type = HabitType.QUANTITATIVE,
                    goal = 8, checkIns = daily(21, times = 8) + List(5) { at(today, 9 + it) }),
                Habit(name = t("Ler 20 minutos", "Read for 20 minutes"),
                    checkIns = daily(14) + at(today, 21)),
                Habit(name = t("Caminhar", "Go for a walk"), checkIns = daily(30, skip = setOf(4, 11, 19))),
                Habit(name = t("Meditar", "Meditate"), checkIns = daily(9, skip = setOf(3))),
                Habit(name = t("Ginásio", "Gym"), frequency = HabitFrequency.WEEKLY,
                    checkIns = (0..5).map { at(today.minusWeeks(it.toLong())) }),
            )
            habits.forEach { db.habitDao().insert(it) }
        } finally {
            db.close()
        }
    }
}
