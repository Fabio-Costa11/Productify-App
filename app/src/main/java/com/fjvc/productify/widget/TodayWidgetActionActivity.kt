package com.fjvc.productify.widget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.fjvc.productify.EditTaskActivity

/**
 * Recebe os toques nas linhas da lista do widget. Uma lista de widget só aceita um PendingIntent "modelo"
 * para todas as linhas, e abrir um ecrã a partir de um BroadcastReceiver é bloqueado nas versões recentes
 * do Android; por isso o modelo aponta para esta atividade invisível, que:
 * - [ACTION_OPEN_TASK]: abre o EditTaskActivity da tarefa;
 * - [TodayWidgetReceiver.ACTION_COMPLETE_TASK]: passa a conclusão ao [TodayWidgetReceiver].
 * Usa Theme.NoDisplay e fecha-se logo em onCreate (tem de ser antes de onResume).
 */
class TodayWidgetActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val taskId = intent.getStringExtra(TodayWidgetReceiver.EXTRA_TASK_ID)
        if (taskId != null) {
            when (intent.action) {
                ACTION_OPEN_TASK -> startActivity(
                    Intent(this, EditTaskActivity::class.java)
                        .putExtra(EditTaskActivity.EXTRA_TASK_ID, taskId)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                TodayWidgetReceiver.ACTION_COMPLETE_TASK -> sendBroadcast(
                    Intent(this, TodayWidgetReceiver::class.java)
                        .setAction(TodayWidgetReceiver.ACTION_COMPLETE_TASK)
                        .putExtra(TodayWidgetReceiver.EXTRA_TASK_ID, taskId)
                )
            }
        }
        finish()
    }

    companion object {
        const val ACTION_OPEN_TASK = "com.fjvc.productify.widget.action.OPEN_TASK"
    }
}
