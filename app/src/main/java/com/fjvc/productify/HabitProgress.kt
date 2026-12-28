package com.fjvc.productify

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/*
 * Progresso de um hábito para o cartão da lista (HabitAdapter). Funções puras, com "agora" e fuso como
 * parâmetros, para os testes unitários as poderem fixar; a app usa os valores por omissão.
 *
 * O objetivo é do período do hábito: do dia nos diários, da semana (segunda a domingo) nos semanais.
 */

/** Registos necessários para cumprir um período: Sim/Não precisa de 1; Quantitativo precisa de [Habit.goal]. */
internal val Habit.neededPerPeriod: Int
    get() = if (type == HabitType.YES_NO) 1 else goal.coerceAtLeast(1)

/** Registos no período atual: hoje nos hábitos diários, esta semana (segunda a domingo) nos semanais. */
internal fun Habit.currentPeriodProgress(
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
): Int {
    val current = periodIndex(nowMillis, zone)
    return checkIns.count { periodIndex(it, zone) == current }
}

/** O período atual (hoje ou esta semana) já está cumprido. */
internal fun Habit.isCurrentPeriodDone(
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
): Boolean = currentPeriodProgress(nowMillis, zone) >= neededPerPeriod

/** Um dia da faixa da semana no cartão do hábito. */
internal data class WeekStripDay(val date: LocalDate, val marked: Boolean)

/**
 * Os 7 dias da semana atual, de segunda a domingo (as mesmas semanas das sequências, ver [weekIndex]).
 * Diários: marca os dias em que o objetivo do dia foi cumprido.
 * Semanais: o objetivo é da semana inteira, por isso marca os dias que tenham algum registo.
 */
internal fun Habit.weekStrip(
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()
): List<WeekStripDay> {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val countByDay = checkIns.groupingBy { dayIndex(it, zone) }.eachCount()
    val neededPerDay = when (frequency) {
        HabitFrequency.DAILY -> neededPerPeriod
        HabitFrequency.WEEKLY -> 1
    }
    return (0L until 7L).map { offset ->
        val date = monday.plusDays(offset)
        WeekStripDay(date, (countByDay[date.toEpochDay()] ?: 0) >= neededPerDay)
    }
}
