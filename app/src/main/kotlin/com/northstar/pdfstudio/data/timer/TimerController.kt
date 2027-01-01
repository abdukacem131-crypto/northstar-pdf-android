package com.northstar.pdfstudio.data.timer

import android.os.SystemClock
import com.northstar.pdfstudio.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TimerState(
    val durationMs: Long = 25 * 60_000L,
    val remainingMs: Long = 25 * 60_000L,
    val elapsedMs: Long = 0L,
    val running: Boolean = false,
    val finished: Boolean = false,
)

/**
 * App-scoped study timer. One instance lives in the application container, so the countdown
 * continues across navigation, sheets and configuration changes. Closing the panel never resets
 * it. It intentionally ends when Android kills the app process; no notification is posted.
 */
class TimerController(
    private val scope: CoroutineScope,
    private val settingsRepository: SettingsRepository,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private var ticker: Job? = null
    private var endAt = 0L
    private var appliedMinutes = -1

    init {
        scope.launch {
            settingsRepository.settings.collect { settings ->
                val minutes = settings.timerDurationMinutes.coerceIn(1, 240)
                if (minutes == appliedMinutes) return@collect
                appliedMinutes = minutes
                val duration = minutes * 60_000L
                _state.update { current ->
                    if (current.running) {
                        current.copy(durationMs = duration)
                    } else {
                        current.copy(durationMs = duration, remainingMs = duration, elapsedMs = 0L, finished = false)
                    }
                }
            }
        }
    }

    fun start() {
        val current = _state.value
        if (current.running) return
        val remaining = if (current.remainingMs <= 0L) current.durationMs else current.remainingMs
        endAt = clock() + remaining
        _state.update {
            it.copy(
                running = true,
                finished = false,
                remainingMs = remaining,
                elapsedMs = (it.durationMs - remaining).coerceAtLeast(0L),
            )
        }
        startTicker()
    }

    fun pause() {
        val current = _state.value
        if (!current.running) return
        ticker?.cancel()
        ticker = null
        val remaining = (endAt - clock()).coerceAtLeast(0L)
        _state.update {
            it.copy(
                running = false,
                remainingMs = remaining,
                elapsedMs = (it.durationMs - remaining).coerceAtLeast(0L),
            )
        }
    }

    fun reset() {
        ticker?.cancel()
        ticker = null
        _state.update {
            it.copy(running = false, finished = false, remainingMs = it.durationMs, elapsedMs = 0L)
        }
    }

    /** Persists the duration in settings; when idle, the timer also resets to the new duration. */
    fun setDurationMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 240)
        scope.launch { settingsRepository.update { it.copy(timerDurationMinutes = clamped) } }
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                val remaining = (endAt - clock()).coerceAtLeast(0L)
                if (remaining <= 0L) {
                    _state.update {
                        it.copy(running = false, finished = true, remainingMs = 0L, elapsedMs = it.durationMs)
                    }
                    break
                }
                _state.update {
                    it.copy(remainingMs = remaining, elapsedMs = (it.durationMs - remaining).coerceAtLeast(0L))
                }
                delay(TICK_MS)
            }
        }
    }

    private companion object {
        const val TICK_MS = 250L
    }
}
