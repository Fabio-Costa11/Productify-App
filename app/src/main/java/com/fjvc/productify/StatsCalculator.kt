package com.fjvc.productify

import java.time.ZoneId

/** Tarefas concluídas num dia; [dayIndex] é o número do dia (ver [dayIndex]). */
data class DayCount(val dayIndex: Long, val count: Int)

/**
 * Cumprimento de um hábito numa janela recente: [completed] de [total] períodos (dias ou semanas).
 * A janela começa no primeiro registo do hábito se ele for mais recente do que o início da janela,
 * para um hábito novo não aparecer com uma taxa baixa só por não existir antes.
 */
data class CompletionRate(val completed: Int, val total: Int) {
    val percent: Int get() = if (total == 0) 0 else Math.round(completed * 100f / total)
}

data class HabitStats(
    val habit: Habit,
    val currentStreak: Int,
    val bestStreak: Int,
    /** null quando o hábito ainda não tem nenhum período com dados para avaliar. */
    val completionRate: CompletionRate?
)

data class StatsSnapshot(
    val tasksCompletedToday: Int,
    val habitsDoneToday: Int,
    val habitsTotal: Int,
    /** Os últimos 7 dias, do mais antigo para hoje (sempre 7 elementos). */
    val tasksLast7Days: List<DayCount>,
    val tasksLast4Weeks: Int,
    val habitStats: List<HabitStats>,
    val perfectDaysStreak: Int
)

/**
 * Cálculos do ecrã de Estatísticas, sem Android: recebe as listas, o instante atual e o fuso horário,
 * para poder ser testado na JVM com datas fixas. As sequências vêm de [Habit.getCurrentStreak] e [Habit.getBestStreak].
 */
class StatsCalculator(private val zone: ZoneId = ZoneId.systemDefault()) {

    fun snapshot(completedTasks: List<CompletedTask>, habits: List<Habit>, nowMillis: Long): StatsSnapshot {
        val last7 = tasksPerDay(completedTasks, nowMillis, days = 7)
        return StatsSnapshot(
            tasksCompletedToday = last7.last().count,
            habitsDoneToday = habits.count { isDoneInCurrentPeriod(it, nowMillis) },
            habitsTotal = habits.size,
            tasksLast7Days = last7,
            tasksLast4Weeks = tasksPerDay(completedTasks, nowMillis, days = 28).sumOf { it.count },
            habitStats = habits.map { habitStats(it, nowMillis) },
            perfectDaysStreak = perfectDaysStreak(habits, nowMillis)
        )
    }

    /** Tarefas concluídas em cada um dos últimos [days] dias (inclui hoje), do mais antigo para o mais recente. */
    fun tasksPerDay(completedTasks: List<CompletedTask>, nowMillis: Long, days: Int): List<DayCount> {
        val today = dayIndex(nowMillis, zone)
        val counts = completedTasks.groupingBy { dayIndex(it.completionDate, zone) }.eachCount()
        return ((today - days + 1)..today).map { DayCount(it, counts[it] ?: 0) }
    }

    /** Cumprido hoje (diário) ou já cumprido esta semana (semanal). */
    fun isDoneInCurrentPeriod(habit: Habit, nowMillis: Long): Boolean =
        habit.periodIndex(nowMillis, zone) in habit.completedPeriods(zone)

    fun habitStats(habit: Habit, nowMillis: Long): HabitStats = HabitStats(
        habit = habit,
        currentStreak = habit.getCurrentStreak(nowMillis, zone),
        bestStreak = habit.getBestStreak(zone),
        completionRate = completionRate(habit, nowMillis)
    )

    /**
     * Taxa de cumprimento nos últimos 30 dias (hábitos diários) ou nas últimas 4 semanas (semanais).
     * Tal como na sequência, o período atual só entra se já estiver cumprido: um dia ainda a decorrer não baixa a taxa.
     */
    fun completionRate(habit: Habit, nowMillis: Long): CompletionRate? {
        if (habit.checkIns.isEmpty()) return null
        val window = if (habit.frequency == HabitFrequency.DAILY) RATE_WINDOW_DAYS else RATE_WINDOW_WEEKS

        val completed = habit.completedPeriods(zone)
        val current = habit.periodIndex(nowMillis, zone)
        val end = if (current in completed) current else current - 1
        val firstPeriod = habit.checkIns.minOf { habit.periodIndex(it, zone) }
        val start = maxOf(end - window + 1, firstPeriod)
        if (start > end) return null

        val range = start..end
        return CompletionRate(completed = completed.count { it in range }, total = (end - start + 1).toInt())
    }

    /**
     * Dias perfeitos seguidos: dias em que todos os hábitos diários foram cumpridos.
     * Um hábito só conta a partir do dia do seu primeiro registo (a base de dados não guarda a data de criação),
     * e os hábitos semanais não entram. Hoje ainda por completar não quebra a sequência.
     */
    fun perfectDaysStreak(habits: List<Habit>, nowMillis: Long): Int {
        val daily = habits.filter { it.frequency == HabitFrequency.DAILY && it.checkIns.isNotEmpty() }
        if (daily.isEmpty()) return 0

        val firstDay = daily.associateWith { h -> h.checkIns.minOf { dayIndex(it, zone) } }
        val completedDays = daily.associateWith { it.completedPeriods(zone) }

        fun isPerfect(day: Long): Boolean {
            val active = daily.filter { firstDay.getValue(it) <= day }
            return active.isNotEmpty() && active.all { day in completedDays.getValue(it) }
        }

        val today = dayIndex(nowMillis, zone)
        val earliest = firstDay.values.min()
        var day = if (isPerfect(today)) today else today - 1
        var streak = 0
        while (day >= earliest && isPerfect(day)) {
            streak++
            day--
        }
        return streak
    }

    companion object {
        const val RATE_WINDOW_DAYS = 30
        const val RATE_WINDOW_WEEKS = 4
    }
}
