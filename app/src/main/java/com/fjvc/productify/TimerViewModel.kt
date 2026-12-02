package com.fjvc.productify

import android.os.SystemClock
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TimerPhase(val durationMillis: Long) {
    FOCUS(25 * 60 * 1000L),
    SHORT_BREAK(5 * 60 * 1000L),
    LONG_BREAK(15 * 60 * 1000L)
}

enum class TimerStatus { RUNNING, PAUSED, STOPPED }

data class TimerUiState(
    val phase: TimerPhase,
    val status: TimerStatus,
    val remainingMillis: Long,
    val focusSessions: Int
)

/** Sessão que acabou e ainda espera resposta no diálogo; [next] é a fase sugerida a seguir. */
data class FinishedSession(val phase: TimerPhase, val next: TimerPhase)

/**
 * Estado do temporizador Pomodoro. Fica no ViewModel (e não na Activity) para não se perder ao rodar o ecrã,
 * e é guardado no SavedStateHandle para se manter mesmo quando o Android mata o processo em segundo plano.
 *
 * A contagem é feita a partir da hora de fim ([clock] = SystemClock.elapsedRealtime), por isso não acumula
 * atrasos e continua certa depois de o processo ser recriado. O ciclo termina sozinho quando o ecrã é
 * fechado (viewModelScope é cancelado em onCleared).
 */
class TimerViewModel @JvmOverloads constructor(
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val clock: () -> Long = { SystemClock.elapsedRealtime() }
) : ViewModel() {

    private var phase = savedState.get<String>(KEY_PHASE)?.let(TimerPhase::valueOf) ?: TimerPhase.FOCUS
    private var status = savedState.get<String>(KEY_STATUS)?.let(TimerStatus::valueOf) ?: TimerStatus.STOPPED
    private var remainingMillis = savedState.get<Long>(KEY_REMAINING) ?: phase.durationMillis
    private var endsAt = savedState.get<Long>(KEY_ENDS_AT) ?: 0L
    private var focusSessions = savedState.get<Int>(KEY_FOCUS_SESSIONS) ?: 0

    private var ticker: Job? = null

    private val _uiState = MutableLiveData<TimerUiState>()
    val uiState: LiveData<TimerUiState> get() = _uiState

    private val _finishedSession = MutableLiveData<FinishedSession?>(
        savedState.get<String>(KEY_FINISHED_PHASE)?.let { finished(TimerPhase.valueOf(it)) }
    )
    val finishedSession: LiveData<FinishedSession?> get() = _finishedSession

    init {
        if (status == TimerStatus.RUNNING) {
            tick() // processo recriado a meio de uma sessão: retoma, ou termina se o tempo já passou
        } else {
            publish()
        }
    }

    fun startOrPause() {
        if (status == TimerStatus.RUNNING) pause() else start()
    }

    fun start() {
        if (status == TimerStatus.RUNNING) return
        if (status == TimerStatus.STOPPED) remainingMillis = phase.durationMillis
        endsAt = clock() + remainingMillis
        status = TimerStatus.RUNNING
        tick()
    }

    fun pause() {
        if (status != TimerStatus.RUNNING) return
        ticker?.cancel()
        remainingMillis = (endsAt - clock()).coerceAtLeast(0L)
        status = TimerStatus.PAUSED
        publish()
    }

    fun stop() {
        ticker?.cancel()
        status = TimerStatus.STOPPED
        remainingMillis = phase.durationMillis
        publish()
    }

    /** Muda de fase (por exemplo, "Começar Pausa Curta" no diálogo) e deixa o temporizador parado. */
    fun switchTo(next: TimerPhase) {
        phase = next
        dismissFinishedSession()
        stop()
    }

    fun dismissFinishedSession() {
        _finishedSession.value = null
        savedState[KEY_FINISHED_PHASE] = null
    }

    private fun tick() {
        ticker?.cancel()
        val left = endsAt - clock()
        if (left <= 0L) {
            finishSession()
            return
        }
        remainingMillis = left
        publish()
        ticker = viewModelScope.launch {
            while (true) {
                // Acorda em cada mudança de segundo inteiro, para o ecrã passar de 24:59 para 24:58 a tempo.
                val untilNextSecond = remainingMillis % 1000L
                delay(if (untilNextSecond == 0L) 1000L else untilNextSecond)
                val now = endsAt - clock()
                if (now <= 0L) {
                    finishSession()
                    break
                }
                remainingMillis = now
                publish()
            }
        }
    }

    private fun finishSession() {
        status = TimerStatus.STOPPED
        if (phase == TimerPhase.FOCUS) focusSessions++
        remainingMillis = phase.durationMillis
        _finishedSession.value = finished(phase)
        savedState[KEY_FINISHED_PHASE] = phase.name
        publish()
    }

    private fun finished(phase: TimerPhase) = FinishedSession(
        phase = phase,
        next = when {
            phase != TimerPhase.FOCUS -> TimerPhase.FOCUS
            focusSessions % 4 == 0 -> TimerPhase.LONG_BREAK
            else -> TimerPhase.SHORT_BREAK
        }
    )

    private fun publish() {
        savedState[KEY_PHASE] = phase.name
        savedState[KEY_STATUS] = status.name
        savedState[KEY_REMAINING] = remainingMillis
        savedState[KEY_ENDS_AT] = endsAt
        savedState[KEY_FOCUS_SESSIONS] = focusSessions
        _uiState.value = TimerUiState(phase, status, remainingMillis, focusSessions)
    }

    companion object {
        private const val KEY_PHASE = "timer_phase"
        private const val KEY_STATUS = "timer_status"
        private const val KEY_REMAINING = "timer_remaining"
        private const val KEY_ENDS_AT = "timer_ends_at"
        private const val KEY_FOCUS_SESSIONS = "timer_focus_sessions"
        private const val KEY_FINISHED_PHASE = "timer_finished_phase"

        /** "mm:ss" arredondado para cima: mostra 25:00 no início e 00:01 no último segundo. */
        fun formatRemaining(millis: Long): String {
            val totalSeconds = (millis.coerceAtLeast(0L) + 999L) / 1000L
            return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
        }
    }
}
