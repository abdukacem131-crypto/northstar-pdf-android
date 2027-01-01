package com.northstar.pdfstudio.data.timer

import com.northstar.pdfstudio.core.model.AppSettings
import com.northstar.pdfstudio.domain.repository.SettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TimerControllerTest {

    private class FakeSettings(initial: AppSettings) : SettingsRepository {
        val state = MutableStateFlow(initial)
        override val settings: Flow<AppSettings> = state
        override suspend fun update(transform: (AppSettings) -> AppSettings) {
            state.value = transform(state.value)
        }

        override suspend fun reset() {
            state.value = AppSettings()
        }
    }

    @Test
    fun `timer counts down pauses resumes finishes and resets`() = runTest {
        val repo = FakeSettings(AppSettings(timerDurationMinutes = 25))
        val controller = TimerController(backgroundScope, repo, clock = { testScheduler.currentTime })
        runCurrent()
        assertEquals(25 * 60_000L, controller.state.value.remainingMs)

        controller.start()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(24 * 60_000L, controller.state.value.remainingMs)
        assertEquals(60_000L, controller.state.value.elapsedMs)
        assertTrue(controller.state.value.running)

        controller.pause()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(24 * 60_000L, controller.state.value.remainingMs)
        assertFalse(controller.state.value.running)

        controller.start()
        advanceTimeBy(24 * 60_000 + 500)
        runCurrent()
        assertTrue(controller.state.value.finished)
        assertFalse(controller.state.value.running)
        assertEquals(0L, controller.state.value.remainingMs)
        assertEquals(25 * 60_000L, controller.state.value.elapsedMs)

        controller.reset()
        assertEquals(25 * 60_000L, controller.state.value.remainingMs)
        assertEquals(0L, controller.state.value.elapsedMs)
        assertFalse(controller.state.value.finished)
    }

    @Test
    fun `duration changes persist and unrelated settings do not reset a running timer`() = runTest {
        val repo = FakeSettings(AppSettings(timerDurationMinutes = 25))
        val controller = TimerController(backgroundScope, repo, clock = { testScheduler.currentTime })
        runCurrent()

        controller.setDurationMinutes(10)
        runCurrent()
        assertEquals(10, repo.state.value.timerDurationMinutes)
        assertEquals(10 * 60_000L, controller.state.value.durationMs)
        assertEquals(10 * 60_000L, controller.state.value.remainingMs)

        controller.start()
        advanceTimeBy(30_000)
        runCurrent()
        repo.update { it.copy(reducedMotion = true) }
        runCurrent()
        assertEquals(10 * 60_000L - 30_000L, controller.state.value.remainingMs)
        assertTrue(controller.state.value.running)
    }
}
