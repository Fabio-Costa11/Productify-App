package com.fjvc.productify.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import com.fjvc.productify.TaskDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Ponto único para atualizar o widget "Hoje".
 *
 * - [notifyChanged]: chamar depois de mudar tarefas fora do fluxo normal (ex.: importar uma cópia de segurança).
 *   Pode ser chamado de qualquer thread e não faz nada se não houver widgets no ecrã inicial.
 * - [observeTaskChanges]: ligado no arranque da app; observa a tabela das tarefas no Room e chama
 *   [notifyChanged] sempre que muda (inserir, editar, concluir, apagar), venha a mudança de onde vier.
 * - [scheduleMidnightRefresh]: alarme inexato à meia-noite para o widget mudar de dia.
 */
object WidgetUpdater {

    private const val TAG = "WidgetUpdater"
    private const val REQUEST_MIDNIGHT = 7_001

    /** Pede ao widget que volte a ler as tarefas (cabeçalho e lista). */
    fun notifyChanged(context: Context) {
        val appContext = context.applicationContext
        val ids = widgetIds(appContext)
        if (ids.isEmpty()) return
        val intent = Intent(appContext, TodayWidgetProvider::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        appContext.sendBroadcast(intent)
    }

    /** Atualiza o widget sempre que a tabela das tarefas muda, enquanto o processo da app estiver vivo. */
    fun observeTaskChanges(context: Context, taskDao: TaskDao, scope: CoroutineScope) {
        val appContext = context.applicationContext
        scope.launch {
            taskDao.observeAllTasks()
                .distinctUntilChanged()
                .drop(1) // a primeira emissão é o estado atual, não uma mudança
                .catch { Log.w(TAG, "Stopped observing tasks for the widget", it) }
                .collect { notifyChanged(appContext) }
        }
    }

    /** Agenda (ou volta a agendar) a atualização logo a seguir à próxima meia-noite. */
    fun scheduleMidnightRefresh(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return
        val trigger = TodayTasksSelector.nextMidnightMillis(nowMillis, ZoneId.systemDefault()) + 1_000
        // RTC (sem acordar o telemóvel) e inexato: se estiver a dormir, atualiza quando o ecrã acender.
        alarmManager.set(AlarmManager.RTC, trigger, midnightIntent(appContext))
    }

    fun cancelMidnightRefresh(context: Context) {
        val appContext = context.applicationContext
        appContext.getSystemService(AlarmManager::class.java)?.cancel(midnightIntent(appContext))
    }

    internal fun widgetIds(context: Context): IntArray {
        val manager = AppWidgetManager.getInstance(context) ?: return IntArray(0)
        return manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java)) ?: IntArray(0)
    }

    private fun midnightIntent(context: Context): PendingIntent {
        val intent = Intent(context, TodayWidgetReceiver::class.java).setAction(TodayWidgetReceiver.ACTION_MIDNIGHT)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_MIDNIGHT,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
