package vn.paymentalert.app

import androidx.compose.runtime.MonotonicFrameClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.ui.screens.CounterMotionSpec
import vn.paymentalert.app.ui.screens.IncomingChimeMotionState
import vn.paymentalert.app.ui.screens.collectHomeTransferMotion
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.model.PipelineResult
import vn.paymentalert.engine.model.RecordedTransaction

@OptIn(ExperimentalCoroutinesApi::class)
class HomeTransferMotionTest {
    @Test
    fun consecutiveAcceptedEventsPlayOnceEachForTheCurrentSession() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val owner = object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry.createUnsafe(this)
            }
            val home = MutableStateFlow(true)
            val events = MutableSharedFlow<AcceptedEventSignal>(extraBufferCapacity = 8)
            val started = mutableListOf<String>()
            val finished = mutableListOf<String>()
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            backgroundScope.launch {
                collectHomeTransferMotion(owner.lifecycle, home, { home.value }, events, "account", 2) { id ->
                    started += id
                    delay(100)
                    finished += id
                }
            }
            runCurrent()
            events.emit(AcceptedEventSignal("old-session", "account", 1))
            events.emit(AcceptedEventSignal("first", "account", 2))
            events.emit(AcceptedEventSignal("second", "account", 2))
            advanceTimeBy(201)
            assertEquals(listOf("first", "second"), started)
            assertEquals(started, finished)
            owner.lifecycle.currentState = Lifecycle.State.DESTROYED
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun onlyAcceptedPipelineResultsProduceTransferSignals() {
        val transaction = RecordedTransaction(
            id = "incoming",
            bankId = "fixture",
            amountVnd = 50_000L,
            eventAtUtcMs = 0L,
            recordedAtUtcMs = 0L,
            parserVersion = "test",
            announcementStatus = AnnouncementStatus.SKIPPED,
        )
        assertEquals(
            AcceptedEventSignal("incoming", "account"),
            PipelineResult.Accepted(transaction, "key", null).acceptedEventSignal("account"),
        )
        assertNull(PipelineResult.Duplicate("key").acceptedEventSignal("account"))
        assertNull(PipelineResult.Ignored("untrusted-source").acceptedEventSignal("account"))
    }

    @Test
    fun reducedMotionHighlightsOnlyTheAcceptedRowAndClearsItAfterTheNotice() = runTest {
        val motion = IncomingChimeMotionState()
        val job = launch { motion.play("incoming", reducedMotion = true) }
        runCurrent()
        assertEquals("incoming", motion.transactionId)
        assertEquals(1f, motion.rowNoticeAlpha.value)
        assertEquals(0f, motion.rotation.value)
        assertEquals(1f, motion.scale.value)
        assertEquals(0f, motion.haloAlpha.value)

        advanceTimeBy(CounterMotionSpec.ROW_NOTICE_MS.toLong() - 1)
        assertEquals("incoming", motion.transactionId)
        advanceTimeBy(1)
        runCurrent()
        assertTrue(job.isCompleted)
        assertNull(motion.transactionId)
        assertEquals(0f, motion.rowNoticeAlpha.value)
    }

    @Test
    fun playsOnlyOnResumedHomeAndCancelsOnPauseOrTabChangeWithoutReplay() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val owner = object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry.createUnsafe(this)
            }
            val home = MutableStateFlow(true)
            val events = MutableSharedFlow<AcceptedEventSignal>(extraBufferCapacity = 8)
            val played = mutableListOf<String>()
            val stopped = mutableListOf<String>()
            val motion = IncomingChimeMotionState()
            val clock = object : MonotonicFrameClock {
                override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                    delay(16)
                    return onFrame(testScheduler.currentTime * 1_000_000)
                }
            }
            owner.lifecycle.currentState = Lifecycle.State.STARTED
            backgroundScope.launch(clock) {
                collectHomeTransferMotion(owner.lifecycle, home, { home.value }, events, "account") { id ->
                    played += id
                    try {
                        motion.play(id, reducedMotion = false)
                    } finally {
                        stopped += id
                    }
                }
            }
            runCurrent()

            events.emit(AcceptedEventSignal("background", "account"))
            runCurrent()
            assertEquals(emptyList<String>(), played)

            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            runCurrent()
            events.emit(AcceptedEventSignal("other-account", "another"))
            events.emit(AcceptedEventSignal("first", "account"))
            runCurrent()
            assertEquals(listOf("first"), played)
            advanceTimeBy(160)
            runCurrent()
            assertEquals("first", motion.transactionId)
            assertTrue(motion.rotation.value != 0f)
            assertTrue(motion.haloAlpha.value > 0f)
            assertTrue(motion.rowNoticeAlpha.value > 0f)

            home.value = false
            events.emit(AcceptedEventSignal("outgoing-crossfade", "account"))
            runCurrent()
            assertEquals(listOf("first"), stopped)
            assertEquals(listOf("first"), played)
            assertEquals(0, events.subscriptionCount.value)
            assertNull(motion.transactionId)
            assertEquals(0f, motion.rotation.value)
            assertEquals(1f, motion.scale.value)
            assertEquals(0f, motion.haloAlpha.value)
            assertEquals(0f, motion.rowNoticeAlpha.value)

            home.value = true
            runCurrent()
            assertEquals(listOf("first"), played)
            events.emit(AcceptedEventSignal("second", "account"))
            runCurrent()

            owner.lifecycle.currentState = Lifecycle.State.STARTED
            events.emit(AcceptedEventSignal("pausing", "account"))
            runCurrent()
            assertEquals(listOf("first", "second"), stopped)
            assertEquals(0, events.subscriptionCount.value)

            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            runCurrent()
            assertEquals(listOf("first", "second"), played)
            owner.lifecycle.currentState = Lifecycle.State.DESTROYED
            runCurrent()
        } finally {
            Dispatchers.resetMain()
        }
    }
}
