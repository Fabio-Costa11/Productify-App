package com.fjvc.productify

data class TaskWithCategory(
    val task: Task,
    /** null quando a tarefa não tem categoria; o TaskAdapter mostra então R.string.no_category. */
    val categoryName: String?
)
