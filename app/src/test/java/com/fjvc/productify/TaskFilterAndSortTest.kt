package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Tests for filterAndSortTasks(): priority filter, category name and the three sort orders. */
class TaskFilterAndSortTest {

    private val work = Category(id = "c-work", name = "Trabalho")
    private val home = Category(id = "c-home", name = "Casa")
    private val categories = listOf(work, home)

    private val day = 24 * 60 * 60 * 1000L

    private val reportHigh = Task(
        id = "t1", title = "Relatório", priority = Priority.HIGH, categoryId = work.id,
        creationDate = 1_000 * day, dueDate = 1_005 * day
    )
    private val shoppingLow = Task(
        id = "t2", title = "Compras", priority = Priority.LOW, categoryId = home.id,
        creationDate = 1_003 * day, dueDate = 1_001 * day
    )
    private val emailMedium = Task(
        id = "t3", title = "Responder emails", priority = Priority.MEDIUM, categoryId = null,
        creationDate = 1_001 * day, dueDate = null
    )
    private val meetingHigh = Task(
        id = "t4", title = "Preparar reunião", priority = Priority.HIGH, categoryId = work.id,
        creationDate = 1_002 * day, dueDate = 1_003 * day
    )
    private val tasks = listOf(reportHigh, shoppingLow, emailMedium, meetingHigh)

    private fun List<TaskWithCategory>.ids() = map { it.task.id }

    // ---------- Filter ----------

    @Test
    fun noFilter_returnsAllTasks() {
        val result = filterAndSortTasks(tasks, categories, filter = null, sortOrder = SortOrder.BY_PRIORITY)

        assertThat(result.ids()).containsExactly("t1", "t2", "t3", "t4")
    }

    @Test
    fun priorityFilter_returnsOnlyTasksWithThatPriority() {
        val result = filterAndSortTasks(tasks, categories, filter = Priority.HIGH, sortOrder = SortOrder.BY_PRIORITY)

        assertThat(result.ids()).containsExactly("t1", "t4")
        assertThat(result.map { it.task.priority }).containsExactly(Priority.HIGH, Priority.HIGH)
    }

    @Test
    fun filterWithNoTasksOfThatPriority_returnsEmptyList() {
        val onlyHigh = listOf(reportHigh, meetingHigh)

        val result = filterAndSortTasks(onlyHigh, categories, filter = Priority.LOW, sortOrder = SortOrder.BY_PRIORITY)

        assertThat(result).isEmpty()
    }

    @Test
    fun emptyTaskList_returnsEmptyList() {
        assertThat(filterAndSortTasks(emptyList(), categories, null, SortOrder.BY_DUE_DATE)).isEmpty()
    }

    // ---------- Category ----------

    @Test
    fun taskWithCategory_showsCategoryName() {
        val result = filterAndSortTasks(listOf(reportHigh, shoppingLow), categories, null, SortOrder.BY_PRIORITY)

        assertThat(result.associate { it.task.id to it.categoryName })
            .containsExactly("t1", "Trabalho", "t2", "Casa")
    }

    @Test
    fun taskWithoutCategory_showsNoCategoryLabel() {
        val result = filterAndSortTasks(listOf(emailMedium), categories, null, SortOrder.BY_PRIORITY)

        assertThat(result.single().categoryName).isEqualTo("Sem Categoria")
    }

    @Test
    fun taskWithDeletedCategory_showsNoCategoryLabel() {
        val orphan = reportHigh.copy(categoryId = "c-apagada")

        val result = filterAndSortTasks(listOf(orphan), categories, null, SortOrder.BY_PRIORITY)

        assertThat(result.single().categoryName).isEqualTo("Sem Categoria")
    }

    // ---------- Sorting ----------

    @Test
    fun sortByPriority_putsHighBeforeMediumAndLow() {
        val result = filterAndSortTasks(tasks, categories, null, SortOrder.BY_PRIORITY)

        assertThat(result.map { it.task.priority })
            .containsExactly(Priority.HIGH, Priority.HIGH, Priority.MEDIUM, Priority.LOW).inOrder()
    }

    @Test
    fun samePriority_mostRecentlyCreatedTaskComesFirst() {
        val result = filterAndSortTasks(tasks, categories, null, SortOrder.BY_PRIORITY)

        // t4 was created after t1, both with high priority
        assertThat(result.ids()).containsExactly("t4", "t1", "t3", "t2").inOrder()
    }

    @Test
    fun sortByDueDate_putsNearestDueDateFirstAndTasksWithoutDueDateLast() {
        val result = filterAndSortTasks(tasks, categories, null, SortOrder.BY_DUE_DATE)

        // due dates: t2 = 1001, t4 = 1003, t1 = 1005, t3 = no due date
        assertThat(result.ids()).containsExactly("t2", "t4", "t1", "t3").inOrder()
    }

    @Test
    fun sortByCreationDate_putsNewestFirst() {
        val result = filterAndSortTasks(tasks, categories, null, SortOrder.BY_CREATION_DATE)

        // created: t2 = 1003, t4 = 1002, t3 = 1001, t1 = 1000
        assertThat(result.ids()).containsExactly("t2", "t4", "t3", "t1").inOrder()
    }

    @Test
    fun filterAndSort_workTogether() {
        val extraHigh = Task(
            id = "t5", title = "Entregar proposta", priority = Priority.HIGH, categoryId = home.id,
            creationDate = 999 * day, dueDate = 1_002 * day
        )

        val result = filterAndSortTasks(tasks + extraHigh, categories, Priority.HIGH, SortOrder.BY_DUE_DATE)

        // high priority only, by due date: t5 = 1002, t4 = 1003, t1 = 1005
        assertThat(result.ids()).containsExactly("t5", "t4", "t1").inOrder()
    }

    @Test
    fun sorting_doesNotChangeOriginalList() {
        val original = tasks.toList()

        filterAndSortTasks(tasks, categories, Priority.HIGH, SortOrder.BY_CREATION_DATE)

        assertThat(tasks).isEqualTo(original)
    }
}
