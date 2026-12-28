package com.fjvc.productify.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.fjvc.productify.AddTaskActivity
import com.fjvc.productify.MainActivity
import com.fjvc.productify.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZoneId

/**
 * Widget "Hoje" no ecrã inicial: título, quantas tarefas há por fazer hoje, botão "+" e a lista
 * (servida pelo [TodayWidgetService]). Para o atualizar a partir de outro sítio usar [WidgetUpdater.notifyChanged].
 */
class TodayWidgetProvider : AppWidgetProvider() {

    // notifyAppWidgetViewDataChanged e setRemoteAdapter(Intent) estão obsoletos desde a API 35, mas a
    // alternativa (RemoteCollectionItems) só existe a partir da API 31 e a app suporta a 26.
    @Suppress("DEPRECATION")
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val appContext = context.applicationContext
        // goAsync mantém o receiver vivo enquanto a base de dados é lida fora da thread principal.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val count = try {
                    val tasks = widgetDependencies(appContext).taskDao().getPendingTasks()
                    TodayTasksSelector.select(tasks, System.currentTimeMillis(), ZoneId.systemDefault()).totalCount
                } catch (e: Exception) {
                    Log.e(TAG, "Could not read tasks for the widget header", e)
                    null
                }
                appWidgetIds.forEach { id ->
                    appWidgetManager.updateAppWidget(id, buildViews(appContext, id, count))
                }
                appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_list)
                WidgetUpdater.scheduleMidnightRefresh(appContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        WidgetUpdater.scheduleMidnightRefresh(context)
    }

    override fun onDisabled(context: Context) {
        WidgetUpdater.cancelMidnightRefresh(context)
    }

    companion object {
        private const val TAG = "TodayWidgetProvider"
        private const val REQUEST_OPEN_APP = 7_101
        private const val REQUEST_ADD_TASK = 7_102
        private const val REQUEST_LIST_ITEM = 7_103

        /** [pendingCount] null = não foi possível ler (o cabeçalho fica só com o título). */
        @Suppress("DEPRECATION")
        internal fun buildViews(context: Context, appWidgetId: Int, pendingCount: Int?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_today)

            if (pendingCount != null && pendingCount > 0) {
                views.setTextViewText(R.id.widget_count, context.getString(R.string.widget_today_pending_count, pendingCount))
                views.setViewVisibility(R.id.widget_count, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_count, View.GONE)
            }

            // Lista: um Intent por widget (o data distingue-os) para o sistema não reutilizar a fábrica de outro.
            val serviceIntent = Intent(context, TodayWidgetService::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            serviceIntent.data = Uri.parse(serviceIntent.toUri(Intent.URI_INTENT_SCHEME))
            views.setRemoteAdapter(R.id.widget_list, serviceIntent)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)

            // Toque no título abre a app; "+" abre o ecrã de nova tarefa.
            views.setOnClickPendingIntent(
                R.id.widget_header_text,
                activityIntent(context, REQUEST_OPEN_APP, Intent(context, MainActivity::class.java))
            )
            views.setOnClickPendingIntent(
                R.id.widget_add,
                activityIntent(context, REQUEST_ADD_TASK, Intent(context, AddTaskActivity::class.java))
            )

            // Modelo para as linhas da lista: cada linha junta a ação e o id da tarefa (fill-in intent),
            // por isso tem de ser mutável. É explícito (aponta para uma atividade da própria app).
            val template = Intent(context, TodayWidgetActionActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            views.setPendingIntentTemplate(
                R.id.widget_list,
                PendingIntent.getActivity(context, REQUEST_LIST_ITEM, template, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
            )
            return views
        }

        private fun activityIntent(context: Context, requestCode: Int, intent: Intent): PendingIntent =
            PendingIntent.getActivity(
                context,
                requestCode,
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
    }
}
