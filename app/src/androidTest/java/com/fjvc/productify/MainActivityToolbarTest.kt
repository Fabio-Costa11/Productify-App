package com.fjvc.productify

import android.Manifest
import android.os.Build
import android.view.View
import androidx.preference.PreferenceManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A barra superior (toolbar partilhada da MainActivity) fica na mesma posição e com a mesma altura
 * nos três separadores: Tarefas, Hábitos e Estatísticas.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityToolbarTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Before
    fun setUp() {
        // Sem boas-vindas nem pedido de notificações por cima da MainActivity.
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(OnboardingPreferences.KEY_ONBOARDING_DONE, true)
            .commit()
        if (Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(
                context.packageName, Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    @Test
    fun toolbar_isAtTheSamePlaceOnEveryTab() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val positions = linkedMapOf<String, List<Int>>()
            for ((name, destination) in listOf(
                "tasks" to R.id.navigation_tasks,
                "habits" to R.id.navigation_habits,
                "stats" to R.id.navigation_stats,
                "tasks again" to R.id.navigation_tasks
            )) {
                scenario.onActivity { activity ->
                    activity.findViewById<BottomNavigationView>(R.id.bottom_nav_view).selectedItemId = destination
                }
                settle()
                scenario.onActivity { activity ->
                    val toolbar = activity.findViewById<View>(R.id.toolbar)
                    val location = IntArray(2).also { toolbar.getLocationOnScreen(it) }
                    positions[name] = listOf(location[1], toolbar.height)
                }
            }

            val expected = positions.getValue("tasks")
            positions.forEach { (name, value) ->
                assertWithMessage("toolbar [top, height] on $name (all: $positions)").that(value).isEqualTo(expected)
            }
        }
    }

    private fun settle() {
        instrumentation.waitForIdleSync()
        Thread.sleep(800)
        instrumentation.waitForIdleSync()
    }
}
