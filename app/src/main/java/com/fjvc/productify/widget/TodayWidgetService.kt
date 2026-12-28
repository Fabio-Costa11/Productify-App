package com.fjvc.productify.widget

import android.content.Context
import android.content.Intent
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.content.ContextCompat
import com.fjvc.productify.Priority
import com.fjvc.productify.R
import kotlinx.coroutines.runBlocking
import java.time.ZoneId

/** Serve as linhas da lista do widget "Hoje". O sistema liga-se a ele com a permissão BIND_REMOTEVIEWS. */
class TodayWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsService.RemoteViewsFactory = TodayWidgetFactory(applicationContext)
}

/** Lê as tarefas (onDataSetChanged corre numa thread de fundo, por isso pode esperar pela base de dados). */
class TodayWidgetFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    @Volatile
    private var items: List<TodayTask> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        items = try {
            val tasks = runBlocking { widgetDependencies(context).taskDao().getPendingTasks() }
            TodayTasksSelector.select(tasks, System.currentTimeMillis(), ZoneId.systemDefault()).items
        } catch (e: Exception) {
            Log.e(TAG, "Could not read tasks for the widget list", e)
            emptyList()
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_today_item)
        val item = items.getOrNull(position) ?: return views
        val task = item.task

        views.setTextViewText(R.id.widget_item_title, task.title)
        views.setImageViewResource(
            R.id.widget_item_priority,
            when (task.priority) {
                Priority.HIGH -> R.drawable.widget_priority_high
                Priority.MEDIUM -> R.drawable.widget_priority_medium
                Priority.LOW -> R.drawable.widget_priority_low
            }
        )

        when (item.status) {
            DueStatus.OVERDUE -> showDue(views, R.string.date_overdue, R.color.flowtask_red_urgent)
            DueStatus.TODAY -> showDue(views, R.string.date_today, R.color.flowtask_orange_alert)
            DueStatus.NO_DUE_DATE -> views.setViewVisibility(R.id.widget_item_due, View.GONE)
        }

        views.setContentDescription(
            R.id.widget_item_check,
            context.getString(R.string.widget_today_complete_task, task.title)
        )

        // Toque na linha abre a tarefa; toque no círculo conclui-a. Ambos usam o modelo do TodayWidgetProvider.
        views.setOnClickFillInIntent(
            R.id.widget_item_root,
            Intent()
                .setAction(TodayWidgetActionActivity.ACTION_OPEN_TASK)
                .putExtra(TodayWidgetReceiver.EXTRA_TASK_ID, task.id)
        )
        views.setOnClickFillInIntent(
            R.id.widget_item_check,
            Intent()
                .setAction(TodayWidgetReceiver.ACTION_COMPLETE_TASK)
                .putExtra(TodayWidgetReceiver.EXTRA_TASK_ID, task.id)
        )
        return views
    }

    private fun showDue(views: RemoteViews, textRes: Int, colorRes: Int) {
        views.setTextViewText(R.id.widget_item_due, context.getString(textRes))
        views.setTextColor(R.id.widget_item_due, ContextCompat.getColor(context, colorRes))
        views.setViewVisibility(R.id.widget_item_due, View.VISIBLE)
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        items.getOrNull(position)?.task?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private companion object {
        const val TAG = "TodayWidgetFactory"
    }
}
