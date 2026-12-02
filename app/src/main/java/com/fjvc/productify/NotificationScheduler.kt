package com.fjvc.productify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

class NotificationScheduler(private val context: Context) : ReminderAlarms {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun scheduleNotification(taskId: Int, title: String, content: String, timeInMillis: Long) {
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra(NotificationReceiver.NOTIFICATION_ID, taskId)
            putExtra(NotificationReceiver.NOTIFICATION_TITLE, title)
            putExtra(NotificationReceiver.NOTIFICATION_CONTENT, content)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            taskId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Verificar se a app pode agendar alarmes exatos
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            // Se não puder, agende um alarme inexato como fallback.
            // Para uma app real, você poderia guiar o utilizador para as configurações aqui.
            alarmManager.set(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
            return
        }

        // Agendar o alarme exato
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
    }

    override fun cancelNotification(taskId: Int) {
        val intent = Intent(context, NotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            taskId,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        )
        // Se o PendingIntent existir, cancela o alarme
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
        }
    }
}