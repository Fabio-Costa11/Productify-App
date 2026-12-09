package com.fjvc.productify

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import java.util.TimeZone
import javax.inject.Inject

/** O que o TaskReminders precisa do AlarmManager; é uma interface para os testes unitários usarem um falso. */
interface ReminderAlarms {
    fun scheduleNotification(taskId: Int, title: String, content: String, timeInMillis: Long)
    fun cancelNotification(taskId: Int)
}

/**
 * Lembretes das tarefas: um alarme por tarefa, às 09:00 do dia do prazo.
 *
 * Todos os alarmes usam [requestCode] (tirado do id da tarefa), por isso adicionar, editar, concluir
 * e reiniciar o telemóvel referem-se sempre ao mesmo alarme. Se a tarefa tem lembrete fica guardado em
 * [Task.hasReminder], porque o AlarmManager esquece todos os alarmes quando o telemóvel reinicia.
 */
class TaskReminders(
    private val alarms: ReminderAlarms,
    private val reminderTitle: () -> String,
    private val timeZone: () -> TimeZone = { TimeZone.getDefault() }
) {

    /** O que a app usa: alarmes reais do AlarmManager. O Hilt cria-o assim para o TaskViewModel. */
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        NotificationScheduler(context),
        { context.getString(R.string.reminder_label) }
    )

    /** Agenda o lembrete da tarefa, se tiver (um lembrete precisa de prazo). */
    fun schedule(task: Task) {
        val time = reminderTime(task) ?: return
        alarms.scheduleNotification(requestCode(task), reminderTitle(), task.title, time)
    }

    fun cancel(task: Task) {
        alarms.cancelNotification(requestCode(task))
    }

    /** Depois de editar: tira o alarme antigo e agenda o novo, se o lembrete continuar ligado. */
    fun reschedule(task: Task) {
        cancel(task)
        schedule(task)
    }

    /**
     * Depois de o telemóvel reiniciar: volta a agendar os lembretes cuja hora ainda não chegou.
     * Os que já passaram ficam de fora, para não aparecerem todos de uma vez. Devolve quantos agendou.
     */
    fun rescheduleAfterBoot(tasks: List<Task>, now: Long): Int {
        val upcoming = tasks.filter { task -> reminderTime(task)?.let { it > now } ?: false }
        upcoming.forEach(::schedule)
        return upcoming.size
    }

    /** Hora do lembrete da tarefa, ou null se não tiver lembrete. */
    fun reminderTime(task: Task): Long? {
        if (!task.hasReminder) return null
        return task.dueDate?.let { reminderTimeFor(it, timeZone()) }
    }

    companion object {
        /** Código do alarme da tarefa; o mesmo em todos os sítios que o agendam ou cancelam. */
        fun requestCode(task: Task): Int = task.id.hashCode()
    }
}

/** 09:00:00.000, hora local, no dia de [dueDate]. */
internal fun reminderTimeFor(dueDate: Long, timeZone: TimeZone): Long =
    Calendar.getInstance(timeZone).apply {
        timeInMillis = dueDate
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
