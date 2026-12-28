package com.fjvc.productify

/**
 * Guarda a conclusão de uma tarefa: entra no histórico (mesmo id e título) e sai da lista.
 * É o mesmo passo na app (TaskViewModel.completeTask) e no widget "Hoje". O lembrete é cancelado
 * à parte, antes, com [TaskReminders.cancel].
 */
internal suspend fun recordTaskCompletion(task: Task, taskDao: TaskDao, completedTaskDao: CompletedTaskDao) {
    completedTaskDao.insert(CompletedTask(id = task.id, title = task.title))
    taskDao.delete(task)
}
