package com.fjvc.productify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * O AlarmManager esquece todos os alarmes quando o telemóvel reinicia. No fim do arranque, este
 * receiver lê as tarefas com lembrete e volta a agendar as que ainda estão por chegar.
 */
class BootReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun taskDao(): TaskDao
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val appContext = context.applicationContext
        // goAsync mantém o receiver vivo enquanto a base de dados é lida fora da thread principal.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val taskDao = EntryPointAccessors.fromApplication(appContext, Dependencies::class.java).taskDao()
                val count = TaskReminders(appContext)
                    .rescheduleAfterBoot(taskDao.getTasksWithReminder(), System.currentTimeMillis())
                Log.i(TAG, "Rescheduled $count task reminder(s) after boot")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
