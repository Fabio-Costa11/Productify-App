package com.fjvc.productify.widget

import com.fjvc.productify.Task
import java.time.Instant
import java.time.ZoneId

/** Em que dia está o prazo de uma tarefa mostrada no widget "Hoje". */
enum class DueStatus { OVERDUE, TODAY, NO_DUE_DATE }

data class TodayTask(val task: Task, val status: DueStatus)

/** [items] são as linhas a mostrar (no máximo o limite); [totalCount] conta todas as que cabem em "Hoje". */
data class TodaySelection(val items: List<TodayTask>, val totalCount: Int)

/**
 * Escolhe e ordena as tarefas do widget "Hoje". Função pura (sem Android) para ser testada na JVM.
 *
 * - Entram as tarefas com prazo hoje ou em atraso e, depois delas, as sem prazo; as de prazo futuro ficam de fora.
 * - Dentro de cada grupo ordena por prioridade (como [com.fjvc.productify.SortOrder.BY_PRIORITY] na app),
 *   depois pelo prazo mais antigo e por fim pela mais recente.
 * - "Hoje" é o dia de calendário de [nowMillis] no fuso [zone]: a meia-noite muda o dia.
 */
object TodayTasksSelector {

    const val MAX_ITEMS = 10

    fun select(
        tasks: List<Task>,
        nowMillis: Long,
        zone: ZoneId,
        completedIds: Set<String> = emptySet(),
        limit: Int = MAX_ITEMS
    ): TodaySelection {
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val startOfTomorrow = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val selected = tasks
            .filter { it.id !in completedIds }
            .mapNotNull { task ->
                val due = task.dueDate
                val status = when {
                    due == null -> DueStatus.NO_DUE_DATE
                    due < startOfToday -> DueStatus.OVERDUE
                    due < startOfTomorrow -> DueStatus.TODAY
                    else -> null // prazo num dia futuro
                }
                status?.let { TodayTask(task, it) }
            }
            .sortedWith(
                compareBy<TodayTask>(
                    { it.status == DueStatus.NO_DUE_DATE },
                    { it.task.priority },
                    { it.task.dueDate ?: Long.MAX_VALUE },
                    { -it.task.creationDate }
                )
            )

        return TodaySelection(selected.take(limit.coerceAtLeast(0)), selected.size)
    }

    /** Início do dia seguinte a [nowMillis] no fuso [zone] (respeita a mudança de hora). */
    fun nextMidnightMillis(nowMillis: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
            .plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
}
