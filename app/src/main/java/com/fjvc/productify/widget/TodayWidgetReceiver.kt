package com.fjvc.productify.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.fjvc.productify.TaskReminders
import com.fjvc.productify.recordTaskCompletion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Ações do widget "Hoje" que não abrem ecrãs (não exportado: só a própria app lhe envia intents):
 * - [ACTION_COMPLETE_TASK]: conclui a tarefa como a app (cancela o lembrete, guarda no histórico, tira da lista);
 * - [ACTION_MIDNIGHT] e mudanças de data, hora ou fuso: o dia mudou, o widget volta a ler as tarefas.
 */
class TodayWidgetReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        when (intent.action) {
            ACTION_COMPLETE_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                // goAsync mantém o receiver vivo enquanto a base de dados é escrita fora da thread principal.
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        completeTask(appContext, taskId)
                    } catch (e: Exception) {
                        Log.e(TAG, "Could not complete task from the widget", e)
                    } finally {
                        WidgetUpdater.notifyChanged(appContext)
                        pendingResult.finish()
                    }
                }
            }
            ACTION_MIDNIGHT,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> WidgetUpdater.notifyChanged(appContext)
        }
    }

    private suspend fun completeTask(context: Context, taskId: String) {
        val dependencies = widgetDependencies(context)
        val taskDao = dependencies.taskDao()
        // Já concluída (ex.: dois toques seguidos) ou apagada: não há nada a fazer.
        val task = taskDao.findTaskById(taskId) ?: return
        TaskReminders(context).cancel(task)
        recordTaskCompletion(task, taskDao, dependencies.completedTaskDao())
    }

    companion object {
        private const val TAG = "TodayWidgetReceiver"
        const val ACTION_COMPLETE_TASK = "com.fjvc.productify.widget.action.COMPLETE_TASK"
        const val ACTION_MIDNIGHT = "com.fjvc.productify.widget.action.MIDNIGHT"
        const val EXTRA_TASK_ID = "com.fjvc.productify.widget.extra.TASK_ID"
    }
}
