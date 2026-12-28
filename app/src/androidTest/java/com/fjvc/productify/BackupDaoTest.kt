package com.fjvc.productify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** BackupDao: reads everything for the backup and replaces everything in a single transaction on import. */
@RunWith(AndroidJUnit4::class)
class BackupDaoTest : DatabaseTest() {

    private lateinit var backupDao: BackupDao

    private val oldCategory = Category(id = "old-c", name = "Antiga")
    private val oldTask = Task(id = "old-t", title = "Tarefa antiga", priority = Priority.LOW, categoryId = "old-c", creationDate = 1L)
    private val oldHabit = Habit(id = "old-h", name = "Hábito antigo", checkIns = listOf(10L, 20L))
    private val oldCompleted = CompletedTask(id = "old-d", title = "Concluída antiga", completionDate = 2L)

    private val newData = BackupData(
        categories = listOf(Category(id = "c1", name = "Trabalho")),
        tasks = listOf(
            Task(id = "t1", title = "Enviar fatura", priority = Priority.HIGH, categoryId = "c1",
                creationDate = 1_767_225_600_000L, dueDate = 1_767_398_400_000L, hasReminder = true),
            Task(id = "t2", title = "Sem categoria", priority = Priority.MEDIUM, creationDate = 1_767_312_000_000L)
        ),
        habits = listOf(Habit(id = "h1", name = "Beber água", checkIns = listOf(1L, 2L, 3L),
            type = HabitType.QUANTITATIVE, frequency = HabitFrequency.DAILY, goal = 8)),
        completedTasks = listOf(CompletedTask(id = "d1", title = "Pagar renda", completionDate = 1_767_139_200_000L))
    )

    @Before
    fun setUp() = runTest {
        backupDao = db.backupDao()
        db.categoryDao().insert(oldCategory)
        db.taskDao().insert(oldTask)
        db.habitDao().insert(oldHabit)
        db.completedTaskDao().insert(oldCompleted)
    }

    @Test
    fun snapshot_readsAllTables() = runTest {
        val snapshot = backupDao.snapshot()

        assertThat(snapshot).isEqualTo(BackupData(listOf(oldTask), listOf(oldCategory), listOf(oldHabit), listOf(oldCompleted)))
    }

    @Test
    fun replaceAll_deletesOldDataAndInsertsNewData() = runTest {
        backupDao.replaceAll(newData)

        val snapshot = backupDao.snapshot()
        assertThat(snapshot.tasks).containsExactlyElementsIn(newData.tasks)
        assertThat(snapshot.categories).containsExactlyElementsIn(newData.categories)
        assertThat(snapshot.habits).containsExactlyElementsIn(newData.habits)
        assertThat(snapshot.completedTasks).containsExactlyElementsIn(newData.completedTasks)
    }

    @Test
    fun replaceAll_whenAnInsertFails_keepsTheOldData() = runTest {
        // Two habits with the same id: the second insert fails (ABORT) after everything else was deleted and inserted
        val broken = newData.copy(habits = listOf(Habit(id = "dup", name = "A"), Habit(id = "dup", name = "B")))

        try {
            backupDao.replaceAll(broken)
            fail("replaceAll should have failed")
        } catch (expected: Exception) {
            // SQLiteConstraintException; fail() throws an AssertionError, which is not caught here
        }

        val snapshot = backupDao.snapshot()
        assertThat(snapshot).isEqualTo(BackupData(listOf(oldTask), listOf(oldCategory), listOf(oldHabit), listOf(oldCompleted)))
    }
}
