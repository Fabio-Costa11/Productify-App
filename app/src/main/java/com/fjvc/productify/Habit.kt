package com.fjvc.productify

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

enum class HabitType {
    YES_NO,
    QUANTITATIVE
}

enum class HabitFrequency {
    DAILY,
    WEEKLY
}

@Entity(tableName = "habits")
@TypeConverters(Converters::class)
data class Habit(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val checkIns: List<Long> = emptyList(),
    val type: HabitType = HabitType.YES_NO,
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val goal: Int = 1
) {
    /**
     * Sequência atual em períodos seguidos cumpridos: dias para hábitos diários, semanas (segunda a domingo)
     * para hábitos semanais. O período atual ainda por cumprir não quebra a sequência; conta a partir do anterior.
     * nowMillis e zone existem para os testes poderem fixar "hoje" e o fuso; a app usa os valores por omissão.
     */
    fun getCurrentStreak(
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Int {
        val completed = completedPeriods(zone)
        if (completed.isEmpty()) return 0

        val current = periodIndex(nowMillis, zone)
        var period = if (current in completed) current else current - 1
        var streak = 0
        while (period in completed) {
            streak++
            period--
        }
        return streak
    }

    /** Maior número de períodos seguidos cumpridos de sempre (mesma unidade que [getCurrentStreak]). */
    fun getBestStreak(zone: ZoneId = ZoneId.systemDefault()): Int {
        val completed = completedPeriods(zone).sorted()
        if (completed.isEmpty()) return 0

        var best = 1
        var run = 1
        for (i in 1 until completed.size) {
            run = if (completed[i] == completed[i - 1] + 1) run + 1 else 1
            best = maxOf(best, run)
        }
        return best
    }

    /** Índice do período (dia ou semana, conforme a frequência) a que pertence [timestamp]. */
    fun periodIndex(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        when (frequency) {
            HabitFrequency.DAILY -> dayIndex(timestamp, zone)
            HabitFrequency.WEEKLY -> weekIndex(dayIndex(timestamp, zone))
        }

    /**
     * Períodos em que o objetivo foi cumprido. Num período conta o número de registos:
     * Sim/Não precisa de 1; Quantitativo precisa de chegar a [goal] (por dia nos diários, somando a semana nos semanais).
     */
    fun completedPeriods(zone: ZoneId = ZoneId.systemDefault()): Set<Long> {
        val needed = if (type == HabitType.YES_NO) 1 else goal.coerceAtLeast(1)
        return checkIns.groupingBy { periodIndex(it, zone) }.eachCount()
            .filterValues { it >= needed }
            .keys
    }
}

/**
 * Número do dia (dias desde 1970-01-01) no fuso horário do telemóvel.
 * Dias seguidos diferem sempre em 1, também na viragem de um ano bissexto,
 * ao contrário da fórmula antiga ano * 365 + dia do ano (31/12/2024 e 01/01/2025 davam o mesmo número).
 */
internal fun dayIndex(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate().toEpochDay()

/**
 * Número da semana (segunda a domingo) a partir do número do dia. O dia 0 (01/01/1970) foi uma quinta-feira,
 * por isso somar 3 faz cada semana começar à segunda; floorDiv mantém semanas certas antes de 1970.
 */
internal fun weekIndex(dayIndex: Long): Long = Math.floorDiv(dayIndex + 3, 7L)