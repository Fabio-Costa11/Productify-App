package com.fjvc.productify

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

/**
 * Task reminders (TaskReminders): when the reminder goes off, which alarm (request code) each task uses,
 * and which reminders are scheduled again after the phone restarts.
 * Uses a fake AlarmManager and a fixed time zone (Lisbon), so results do not depend on the machine.
 */
class TaskRemindersTest {

    private val alarms = FakeAlarms()
    private val reminders = TaskReminders(alarms, reminderTitle = { "Lembrete" }, timeZone = { LISBON })

    // Due 15 March 2026 (winter time, UTC+0): the reminder is at 09:00 in Lisbon, which is 09:00 UTC
    private val invoice = Task(
        id = "t1", title = "Enviar fatura", priority = Priority.HIGH,
        dueDate = millis("2026-03-15T17:42:13.456Z"), hasReminder = true
    )
    private val invoiceReminder = millis("2026-03-15T09:00:00Z")

    @Test
    fun reminderTimeFor_isNineAmLocalTimeOnDueDate() {
        assertThat(reminderTimeFor(millis("2026-03-15T17:42:13.456Z"), LISBON))
            .isEqualTo(millis("2026-03-15T09:00:00Z"))
    }

    @Test
    fun reminderTimeFor_inSummerTime_isStillNineAmLocalTime() {
        // 10 July is in summer time (UTC+1): 09:00 in Lisbon is 08:00 UTC
        assertThat(reminderTimeFor(millis("2026-07-10T20:15:00Z"), LISBON))
            .isEqualTo(millis("2026-07-10T08:00:00Z"))
    }

    @Test
    fun reminderTimeFor_usesLocalDayNotUtcDay() {
        // 23:30 UTC on 10 July is already 00:30 on 11 July in Lisbon
        assertThat(reminderTimeFor(millis("2026-07-10T23:30:00Z"), LISBON))
            .isEqualTo(millis("2026-07-11T08:00:00Z"))
    }

    @Test
    fun schedule_taskWithReminder_usesTaskIdAsRequestCode() {
        reminders.schedule(invoice)

        assertThat(alarms.events).containsExactly(Scheduled("t1".hashCode(), "Lembrete", "Enviar fatura", invoiceReminder))
    }

    @Test
    fun schedule_taskWithoutReminder_schedulesNothing() {
        reminders.schedule(invoice.copy(hasReminder = false))

        assertThat(alarms.events).isEmpty()
    }

    @Test
    fun schedule_reminderWithoutDueDate_schedulesNothing() {
        reminders.schedule(invoice.copy(dueDate = null))

        assertThat(alarms.events).isEmpty()
    }

    @Test
    fun cancel_usesSameRequestCodeAsSchedule() {
        // Before this fix, adding a task used a random code, so completing it did not cancel the reminder
        reminders.schedule(invoice)
        reminders.cancel(invoice)

        val scheduled = alarms.events.first() as Scheduled
        assertThat(alarms.events.last()).isEqualTo(Cancelled(scheduled.requestCode))
    }

    @Test
    fun reschedule_reminderStillOn_cancelsOldAlarmThenSchedulesNewTime() {
        val edited = invoice.copy(title = "Enviar fatura à Ana", dueDate = millis("2026-03-20T12:00:00Z"))

        reminders.reschedule(edited)

        assertThat(alarms.events).containsExactly(
            Cancelled("t1".hashCode()),
            Scheduled("t1".hashCode(), "Lembrete", "Enviar fatura à Ana", millis("2026-03-20T09:00:00Z"))
        ).inOrder()
    }

    @Test
    fun reschedule_reminderTurnedOff_onlyCancels() {
        reminders.reschedule(invoice.copy(hasReminder = false))

        assertThat(alarms.events).containsExactly(Cancelled("t1".hashCode()))
    }

    @Test
    fun rescheduleAfterBoot_schedulesOnlyUpcomingReminders() {
        val tasks = listOf(
            invoice,                                                             // 15 March 09:00: still to come
            invoice.copy(id = "past", dueDate = millis("2026-03-09T12:00:00Z")), // 9 March: already passed
            invoice.copy(id = "off", hasReminder = false),                       // no reminder
            invoice.copy(id = "no-date", dueDate = null)                         // reminder without a due date
        )

        val count = reminders.rescheduleAfterBoot(tasks, now = millis("2026-03-10T15:00:00Z"))

        assertThat(count).isEqualTo(1)
        assertThat(alarms.events).containsExactly(Scheduled("t1".hashCode(), "Lembrete", "Enviar fatura", invoiceReminder))
    }

    @Test
    fun rescheduleAfterBoot_beforeNineOnDueDate_schedulesTodaysReminder() {
        val count = reminders.rescheduleAfterBoot(listOf(invoice), now = millis("2026-03-15T08:59:59Z"))

        assertThat(count).isEqualTo(1)
        assertThat(alarms.events).containsExactly(Scheduled("t1".hashCode(), "Lembrete", "Enviar fatura", invoiceReminder))
    }

    @Test
    fun rescheduleAfterBoot_reminderTimeAlreadyReached_isSkipped() {
        val count = reminders.rescheduleAfterBoot(listOf(invoice), now = invoiceReminder)

        assertThat(count).isEqualTo(0)
        assertThat(alarms.events).isEmpty()
    }

    private data class Scheduled(val requestCode: Int, val title: String, val content: String, val timeInMillis: Long)
    private data class Cancelled(val requestCode: Int)

    /** Records the calls instead of talking to the AlarmManager. */
    private class FakeAlarms : ReminderAlarms {
        val events = mutableListOf<Any>()

        override fun scheduleNotification(taskId: Int, title: String, content: String, timeInMillis: Long) {
            events += Scheduled(taskId, title, content, timeInMillis)
        }

        override fun cancelNotification(taskId: Int) {
            events += Cancelled(taskId)
        }
    }

    private companion object {
        val LISBON: TimeZone = TimeZone.getTimeZone("Europe/Lisbon")

        fun millis(instant: String): Long = Instant.parse(instant).toEpochMilli()
    }
}
