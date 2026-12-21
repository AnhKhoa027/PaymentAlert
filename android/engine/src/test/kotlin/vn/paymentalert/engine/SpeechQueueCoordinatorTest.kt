package vn.paymentalert.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechItem
import vn.paymentalert.engine.speech.SpeechQueueCoordinator
import vn.paymentalert.engine.speech.SpeechSink

class SpeechQueueCoordinatorTest {
    @Test
    fun cancelledSpeechSkipsTheItemAndReleasesTheDrain() = runTest {
        val statuses = mutableListOf<Pair<String, AnnouncementStatus>>()
        val coordinator = SpeechQueueCoordinator { id, _, status -> statuses.add(id to status) }
        coordinator.enqueue(SpeechItem("first", "Thử giọng đọc.", isTest = true))
        coordinator.enqueue(SpeechItem("second", "Thử lần hai.", isTest = true))
        try {
            coordinator.drain(object : SpeechSink {
                override fun start(utteranceId: String, text: String): CompletableDeferred<Boolean> {
                    throw CancellationException("Synthetic cancellation")
                }
                override fun stop() = Unit
            })
            throw AssertionError("Speech cancellation must propagate")
        } catch (_: CancellationException) {
            assertTrue(("first" to AnnouncementStatus.SKIPPED) in statuses)
        }
        coordinator.drain(object : SpeechSink {
            override fun start(utteranceId: String, text: String) = CompletableDeferred(text.contains("lần hai"))
            override fun stop() = Unit
        })
        assertTrue(("second" to AnnouncementStatus.COMPLETED) in statuses)
    }

    @Test
    fun rechecksAuthorizationBeforeEachUtterance() = runTest {
        var authorized = true
        val utterances = mutableListOf<String>()
        val statuses = mutableListOf<AnnouncementStatus>()
        val queue = SpeechQueueCoordinator(canSpeak = { it.isTest || authorized }) { _, _, status ->
            statuses.add(status)
        }
        queue.enqueue(SpeechItem("payment", "Nhận tiền", isTest = false, repeatCount = 2))
        queue.enqueue(SpeechItem("test", "Đọc thử", isTest = true))
        queue.drain(object : SpeechSink {
            override fun start(utteranceId: String, text: String): CompletableDeferred<Boolean> {
                utterances.add(text)
                authorized = false
                return CompletableDeferred(true)
            }
            override fun stop() = Unit
        })
        assertEquals(listOf("Nhận tiền", "${AnnouncementFormatter.SAFE_TEST_PREFIX} Đọc thử"), utterances)
        assertTrue(AnnouncementStatus.SKIPPED in statuses)
    }

    @Test
    fun enforcesSafeTestPrefixAndSequentialOrderAndQueueBound() = runTest {
        val spoken = mutableListOf<String>()
        val statuses = mutableListOf<Pair<String, AnnouncementStatus>>()
        val coordinator = SpeechQueueCoordinator(maxQueueSize = 2) { id, _, status ->
            statuses.add(id to status)
        }

        assertTrue(coordinator.enqueue(SpeechItem("1", "Nhận năm mươi nghìn đồng.", isTest = true)))
        assertTrue(coordinator.enqueue(SpeechItem("2", "Thông báo nhận mười nghìn đồng.", isTest = false)))
        assertFalse(coordinator.enqueue(SpeechItem("3", "Tràn hàng đợi", isTest = false)))

        coordinator.drain(object : SpeechSink {
            override fun start(utteranceId: String, text: String): CompletableDeferred<Boolean> {
                spoken.add(text)
                return CompletableDeferred(true)
            }
            override fun stop() = Unit
        })

        assertEquals(2, spoken.size)
        assertTrue(spoken[0].startsWith(AnnouncementFormatter.SAFE_TEST_PREFIX))
        assertEquals("Thông báo nhận mười nghìn đồng.", spoken[1])
        assertTrue(statuses.contains("3" to AnnouncementStatus.SKIPPED))
        assertTrue(statuses.contains("1" to AnnouncementStatus.COMPLETED))
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test
    fun revocationStopsPlaybackDropsBothKindsAndFencesOlderProducers() = runTest {
        val statuses = mutableListOf<Pair<String, AnnouncementStatus>>()
        val queue = SpeechQueueCoordinator { id, _, status -> statuses.add(id to status) }
        val started = mutableListOf<String>()
        val playback = CompletableDeferred<Boolean>()
        var stops = 0
        val sink = object : SpeechSink {
            override fun start(utteranceId: String, text: String) = playback.also { started.add(text) }
            override fun stop() {
                stops++
                playback.complete(false)
            }
        }
        val oldGeneration = queue.generation()
        queue.enqueue(SpeechItem("first", "Payment", false, repeatCount = 3))
        queue.enqueue(SpeechItem("second", "Queued payment", false))
        queue.enqueue(SpeechItem("test", "Queued test", true))
        launch { queue.drain(sink) }
        runCurrent()
        queue.cancel()
        assertEquals(1, stops)
        assertFalse(queue.enqueue(SpeechItem("stale", "Old producer", false), oldGeneration))
        runCurrent()
        assertEquals(listOf("Payment"), started)
        for (id in listOf("first", "second", "test", "stale")) {
            assertTrue((id to AnnouncementStatus.SKIPPED) in statuses)
        }
    }
}
