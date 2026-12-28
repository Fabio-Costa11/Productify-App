package com.fjvc.productify

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.fjvc.productify.widget.WidgetUpdater
import com.google.android.material.color.DynamicColors
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

@HiltAndroidApp
class ProductifyApplication : Application() {

    @Inject
    lateinit var taskDao: TaskDao

    /** Vive enquanto o processo da app viver; usado para trabalho que não pertence a nenhum ecrã. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        const val CHANNEL_ID = "task_reminder_channel"
    }

    override fun onCreate() {
        super.onCreate()
        
        // Aplicar o tema guardado na inicialização
        ThemeManager.applyTheme(this)

        // Android 12+: cores do papel de parede (Material You), se a opção estiver ligada nas Definições.
        DynamicColors.applyToActivitiesIfAvailable(this, AppearancePreferences.dynamicColorsOptions)
        createNotificationChannel()

        // O widget "Hoje" é atualizado sempre que as tarefas mudam, venha a mudança de onde vier.
        WidgetUpdater.observeTaskChanges(this, taskDao, appScope)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = getString(R.string.notification_channel_name)
            val descriptionText = getString(R.string.notification_channel_description)
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            // Registar o canal no sistema
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}