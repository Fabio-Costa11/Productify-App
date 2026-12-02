package com.fjvc.productify

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Rule
import org.junit.Test

/**
 * Tests for TimerViewModel with virtual time: the clock is the test scheduler, so a 25-minute
 * session runs instantly and every second is exact.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TimerViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val scheduler get() = mainDispatcherRule.testDispatcher.scheduler

    private val focus = TimerPhase.FOCUS.durationMillis
    private val second = 1_000L
    private val minute = 60 * second

    private fun createViewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        TimerViewModel(savedState, clock = { scheduler.currentTime })

    /** Moves virtual time forward and runs everything due up to and including that moment. */
    private fun advance(millis: Long) {
        scheduler.advanceTimeBy(millis)
        scheduler.runCurrent()
    }

    /** Copy of the saved state, as Android hands it to a ViewModel recreated after process death. */
    private fun SavedStateHandle.restored() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

    private fun TimerViewModel.state() = uiState.value!!

    private fun TimerViewModel.completeFocusSessions(count: Int) = repeat(count) {
        start()
        advance(focus)
        switchTo(TimerPhase.FOCUS)
    }

    // ---------- Start, pause and stop ----------

    @Test
    fun newTimer_isStoppedInFocusWithFullDuration() {
        val viewModel = createViewModel()

        assertThat(viewModel.state()).isEqualTo(TimerUiState(TimerPhase.FOCUS, TimerStatus.STOPPED, focus, 0))
        assertThat(viewModel.finishedSession.value).isNull()
    }

    @Test
    fun start_countsDownOneSecondAtATime() {
        val viewModel = createViewModel()

        viewModel.start()
        advance(second)
        assertThat(viewModel.state().remainingMillis).isEqualTo(focus - second)

        advance(59 * second)
        assertThat(viewModel.state().remainingMillis).isEqualTo(focus - minute)
        assertThat(viewModel.state().status).isEqualTo(TimerStatus.RUNNING)
    }

    @Test
    fun startWhileRunning_doesNotRestartCountdown() {
        val viewModel = createViewModel()
        viewModel.start()
        advance(5 * second)

        viewModel.start()

        assertThat(viewModel.state().remainingMillis).isEqualTo(focus - 5 * second)
    }

    @Test
    fun pause_freezesRemainingTimeWhileTimePasses() {
        val viewModel = createViewModel()
        viewModel.start()
        advance(10 * second)

        viewModel.startOrPause()
        advance(30 * minute)

        assertThat(viewModel.state().status).isEqualTo(TimerStatus.PAUSED)
        assertThat(viewModel.state().remainingMillis).isEqualTo(focus - 10 * second)
        assertThat(viewModel.finishedSession.value).isNull()
    }

    @Test
    fun resumeAfterPause_continuesFromRemainingTime() {
        val viewModel = createViewModel()
        viewModel.start()
        advance(10 * second)
        viewModel.pause()
        advance(minute)

        viewModel.startOrPause()
        advance(second)

        assertThat(viewModel.state().status).isEqualTo(TimerStatus.RUNNING)
        assertThat(viewModel.state().remainingMillis).isEqualTo(focus - 11 * second)
    }

    @Test
    fun pauseInMiddleOfSecond_resumesOnWholeSeconds() {
        val viewModel = createViewModel()
        viewModel.start()
        advance(10 * second + 400)
        viewModel.pause()

        viewModel.start()
        advance(600)

        assertThat(viewModel.state().remainingMillis).isEqualTo(focus - 11 * second)
    }

    @Test
    fun stop_resetsToFullDurationOfCurrentPhase() {
        val viewModel = createViewModel()
        viewModel.start()
        advance(3 * minute)

        viewModel.stop()
        advance(minute)

        assertThat(viewModel.state()).isEqualTo(TimerUiState(TimerPhase.FOCUS, TimerStatus.STOPPED, focus, 0))
    }

    // ---------- End of a session ----------

    @Test
    fun focusSessionEnds_countsSessionAndSuggestsShortBreak() {
        val viewModel = createViewModel()

        viewModel.start()
        advance(focus)

        assertThat(viewModel.state()).isEqualTo(TimerUiState(TimerPhase.FOCUS, TimerStatus.STOPPED, focus, 1))
        assertThat(viewModel.finishedSession.value).isEqualTo(FinishedSession(TimerPhase.FOCUS, TimerPhase.SHORT_BREAK))
    }

    @Test
    fun sessionOneSecondBeforeEnd_isStillRunning() {
        val viewModel = createViewModel()

        viewModel.start()
        advance(focus - second)

        assertThat(viewModel.state().status).isEqualTo(TimerStatus.RUNNING)
        assertThat(viewModel.state().remainingMillis).isEqualTo(second)
        assertThat(viewModel.finishedSession.value).isNull()
    }

    @Test
    fun fourthFocusSession_suggestsLongBreak() {
        val viewModel = createViewModel()
        viewModel.completeFocusSessions(3)

        viewModel.start()
        advance(focus)

        assertThat(viewModel.state().focusSessions).isEqualTo(4)
        assertThat(viewModel.finishedSession.value).isEqualTo(FinishedSession(TimerPhase.FOCUS, TimerPhase.LONG_BREAK))
    }

    @Test
    fun breakEnds_suggestsFocusWithoutCountingSession() {
        val viewModel = createViewModel()
        viewModel.switchTo(TimerPhase.SHORT_BREAK)

        viewModel.start()
        advance(TimerPhase.SHORT_BREAK.durationMillis)

        assertThat(viewModel.state().focusSessions).isEqualTo(0)
        assertThat(viewModel.finishedSession.value).isEqualTo(FinishedSession(TimerPhase.SHORT_BREAK, TimerPhase.FOCUS))
    }

    @Test
    fun switchTo_changesPhaseStopsTimerAndClosesDialog() {
        val viewModel = createViewModel()
        viewModel.start()
        advance(focus)

        viewModel.switchTo(TimerPhase.SHORT_BREAK)

        assertThat(viewModel.state()).isEqualTo(
            TimerUiState(TimerPhase.SHORT_BREAK, TimerStatus.STOPPED, TimerPhase.SHORT_BREAK.durationMillis, 1)
        )
        assertThat(viewModel.finishedSession.value).isNull()
    }

    @Test
    fun dismissFinishedSession_keepsPhaseAndClosesDialog() {
        val viewModel = createViewModel()
        viewModel.start()
        advance(focus)

        viewModel.dismissFinishedSession()

        assertThat(viewModel.state().phase).isEqualTo(TimerPhase.FOCUS)
        assertThat(viewModel.finishedSession.value).isNull()
    }

    // ---------- Restoring after the process is killed ----------

    @Test
    fun restoredWhileRunning_continuesFromSavedEndTime() {
        val savedState = SavedStateHandle()
        createViewModel(savedState).start()
        advance(10 * second)
        val snapshot = savedState.restored()

        advance(5 * second)
        val restored = createViewModel(snapshot)

        assertThat(restored.state().status).isEqualTo(TimerStatus.RUNNING)
        assertThat(restored.state().remainingMillis).isEqualTo(focus - 15 * second)
        advance(second)
        assertThat(restored.state().remainingMillis).isEqualTo(focus - 16 * second)
    }

    @Test
    fun restoredAfterEndTime_finishesSessionAndShowsDialog() {
        val savedState = SavedStateHandle()
        createViewModel(savedState).start()
        advance(10 * second)
        val snapshot = savedState.restored()

        advance(focus)
        val restored = createViewModel(snapshot)

        assertThat(restored.state()).isEqualTo(TimerUiState(TimerPhase.FOCUS, TimerStatus.STOPPED, focus, 1))
        assertThat(restored.finishedSession.value).isEqualTo(FinishedSession(TimerPhase.FOCUS, TimerPhase.SHORT_BREAK))
    }

    @Test
    fun restoredWhilePaused_keepsRemainingTime() {
        val savedState = SavedStateHandle()
        val viewModel = createViewModel(savedState)
        viewModel.switchTo(TimerPhase.LONG_BREAK)
        viewModel.start()
        advance(2 * minute)
        viewModel.pause()

        advance(10 * minute)
        val restored = createViewModel(savedState.restored())

        assertThat(restored.state()).isEqualTo(
            TimerUiState(TimerPhase.LONG_BREAK, TimerStatus.PAUSED, TimerPhase.LONG_BREAK.durationMillis - 2 * minute, 0)
        )
    }

    @Test
    fun restoredWithUnansweredDialog_showsItAgain() {
        val savedState = SavedStateHandle()
        val viewModel = createViewModel(savedState)
        viewModel.completeFocusSessions(3)
        viewModel.start()
        advance(focus)

        val restored = createViewModel(savedState.restored())

        assertThat(restored.state().focusSessions).isEqualTo(4)
        assertThat(restored.finishedSession.value).isEqualTo(FinishedSession(TimerPhase.FOCUS, TimerPhase.LONG_BREAK))
    }

    // ---------- Display ----------

    @Test
    fun formatRemaining_roundsUpToWholeSeconds() {
        assertThat(TimerViewModel.formatRemaining(focus)).isEqualTo("25:00")
        assertThat(TimerViewModel.formatRemaining(focus - 999)).isEqualTo("25:00")
        assertThat(TimerViewModel.formatRemaining(focus - second)).isEqualTo("24:59")
        assertThat(TimerViewModel.formatRemaining(1)).isEqualTo("00:01")
        assertThat(TimerViewModel.formatRemaining(0)).isEqualTo("00:00")
    }
}
