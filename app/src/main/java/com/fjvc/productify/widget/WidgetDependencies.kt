package com.fjvc.productify.widget

import android.content.Context
import com.fjvc.productify.CompletedTaskDao
import com.fjvc.productify.TaskDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** O que as peças do widget (provider, serviço da lista, receiver) precisam do Hilt, como no BootReceiver. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetDependencies {
    fun taskDao(): TaskDao
    fun completedTaskDao(): CompletedTaskDao
}

internal fun widgetDependencies(context: Context): WidgetDependencies =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetDependencies::class.java)
