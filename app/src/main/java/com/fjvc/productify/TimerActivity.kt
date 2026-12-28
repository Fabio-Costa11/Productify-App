package com.fjvc.productify

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.fjvc.productify.databinding.ActivityTimerBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Ecrã do temporizador Pomodoro. Só mostra o estado do [TimerViewModel]: ao rodar o ecrã a Activity é
 * recriada, mas o tempo, a fase e o diálogo de fim de sessão continuam onde estavam.
 */
class TimerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTimerBinding
    private val viewModel: TimerViewModel by viewModels()
    private var completionDialog: AlertDialog? = null

    companion object {
        const val EXTRA_TASK_TITLE = "extra_task_title"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTimerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        binding.taskTitleText.text = intent.getStringExtra(EXTRA_TASK_TITLE)

        binding.startPauseButton.setOnClickListener { viewModel.startOrPause() }
        binding.stopButton.setOnClickListener { viewModel.stop() }

        viewModel.uiState.observe(this) { render(it) }
        viewModel.finishedSession.observe(this) { session ->
            if (session == null) {
                completionDialog?.dismiss()
            } else if (completionDialog?.isShowing != true) {
                showCompletionDialog(session)
            }
        }
    }

    override fun onDestroy() {
        // Fecha a janela sem responder: o ViewModel guarda a sessão e o diálogo volta a aparecer depois de rodar.
        completionDialog?.dismiss()
        completionDialog = null
        super.onDestroy()
    }

    private fun render(state: TimerUiState) {
        binding.timerText.text = TimerViewModel.formatRemaining(state.remainingMillis)
        binding.startPauseButton.text = getString(
            when (state.status) {
                TimerStatus.RUNNING -> R.string.timer_pause
                TimerStatus.PAUSED -> R.string.timer_resume
                TimerStatus.STOPPED -> R.string.timer_start
            }
        )
        binding.toolbar.title = getString(phaseTitle(state.phase))
    }

    private fun showCompletionDialog(session: FinishedSession) {
        val nextLabel = when (session.next) {
            TimerPhase.LONG_BREAK -> R.string.timer_start_long_break
            TimerPhase.SHORT_BREAK -> R.string.timer_start_short_break
            TimerPhase.FOCUS -> R.string.timer_state_focus
        }
        completionDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.timer_session_complete_title)
            .setMessage(R.string.timer_session_complete_message)
            .setPositiveButton(R.string.ok) { _, _ -> viewModel.dismissFinishedSession() }
            .setNegativeButton(nextLabel) { _, _ -> viewModel.switchTo(session.next) }
            .setOnCancelListener { viewModel.dismissFinishedSession() }
            .show()
    }

    private fun phaseTitle(phase: TimerPhase) = when (phase) {
        TimerPhase.FOCUS -> R.string.timer_state_focus
        TimerPhase.SHORT_BREAK -> R.string.timer_state_short_break
        TimerPhase.LONG_BREAK -> R.string.timer_state_long_break
    }
}
