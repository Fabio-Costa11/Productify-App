package com.fjvc.productify

import android.os.Bundle
import android.os.CountDownTimer
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.fjvc.productify.databinding.ActivityTimerBinding

class TimerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTimerBinding

    private var countDownTimer: CountDownTimer? = null
    private var timeLeftInMillis: Long = FOCUS_DURATION_MS
    private var timerState: TimerState = TimerState.FOCUS
    private var timerStatus: TimerStatus = TimerStatus.STOPPED
    private var focusSessions: Int = 0

    companion object {
        const val EXTRA_TASK_TITLE = "extra_task_title"
        private const val FOCUS_DURATION_MS = 25 * 60 * 1000L
        private const val SHORT_BREAK_DURATION_MS = 5 * 60 * 1000L
        private const val LONG_BREAK_DURATION_MS = 15 * 60 * 1000L
    }

    private enum class TimerState { FOCUS, SHORT_BREAK, LONG_BREAK }
    private enum class TimerStatus { RUNNING, PAUSED, STOPPED }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTimerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        binding.taskTitleText.text = intent.getStringExtra(EXTRA_TASK_TITLE)

        binding.startPauseButton.setOnClickListener {
            if (timerStatus == TimerStatus.RUNNING) {
                pauseTimer()
            } else {
                startTimer()
            }
        }

        binding.stopButton.setOnClickListener {
            stopTimer()
        }

        updateUiForState()
    }

    private fun startTimer() {
        if (timerStatus == TimerStatus.STOPPED) {
            timeLeftInMillis = when(timerState) {
                TimerState.FOCUS -> FOCUS_DURATION_MS
                TimerState.SHORT_BREAK -> SHORT_BREAK_DURATION_MS
                TimerState.LONG_BREAK -> LONG_BREAK_DURATION_MS
            }
        }
        
        countDownTimer = object : CountDownTimer(timeLeftInMillis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                timeLeftInMillis = millisUntilFinished
                updateTimerText()
            }

            override fun onFinish() {
                timerStatus = TimerStatus.STOPPED
                if(timerState == TimerState.FOCUS) focusSessions++
                showCompletionDialog()
                updateUiForState()
            }
        }.start()

        timerStatus = TimerStatus.RUNNING
        updateUiForState()
    }

    private fun pauseTimer() {
        countDownTimer?.cancel()
        timerStatus = TimerStatus.PAUSED
        updateUiForState()
    }

    private fun stopTimer() {
        countDownTimer?.cancel()
        timerStatus = TimerStatus.STOPPED
        updateUiForState()
    }

    private fun updateUiForState() {
        when (timerStatus) {
            TimerStatus.RUNNING -> {
                binding.startPauseButton.text = getString(R.string.timer_pause)
            }
            TimerStatus.PAUSED -> {
                binding.startPauseButton.text = getString(R.string.timer_resume)
            }
            TimerStatus.STOPPED -> {
                timeLeftInMillis = when(timerState) {
                    TimerState.FOCUS -> FOCUS_DURATION_MS
                    TimerState.SHORT_BREAK -> SHORT_BREAK_DURATION_MS
                    TimerState.LONG_BREAK -> LONG_BREAK_DURATION_MS
                }
                updateTimerText()
                binding.startPauseButton.text = getString(R.string.timer_start)
            }
        }
        binding.toolbar.title = when (timerState) {
            TimerState.FOCUS -> getString(R.string.timer_state_focus)
            TimerState.SHORT_BREAK -> getString(R.string.timer_state_short_break)
            TimerState.LONG_BREAK -> getString(R.string.timer_state_long_break)
        }
    }

    private fun updateTimerText() {
        val minutes = (timeLeftInMillis / 1000) / 60
        val seconds = (timeLeftInMillis / 1000) % 60
        binding.timerText.text = String.format("%02d:%02d", minutes, seconds)
    }

    private fun showCompletionDialog() {
        val builder = AlertDialog.Builder(this)
            .setTitle(R.string.timer_session_complete_title)
            .setMessage(R.string.timer_session_complete_message)
            .setPositiveButton(R.string.ok) { _, _ -> }

        if (timerState == TimerState.FOCUS) {
            if (focusSessions % 4 == 0) {
                builder.setNegativeButton(R.string.timer_start_long_break) { _, _ ->
                    timerState = TimerState.LONG_BREAK
                    stopTimer()
                }
            } else {
                builder.setNegativeButton(R.string.timer_start_short_break) { _, _ ->
                    timerState = TimerState.SHORT_BREAK
                    stopTimer()
                }
            }
        } else {
             builder.setNegativeButton(getString(R.string.timer_state_focus)) { _, _ ->
                timerState = TimerState.FOCUS
                stopTimer()
            }
        }
        builder.show()
    }
}