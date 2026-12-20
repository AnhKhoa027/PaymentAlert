package vn.paymentalert.engine

import kotlinx.coroutines.CancellationException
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
                override suspend fun speak(utteranceId: String, text: String): Boolean {
                    throw CancellationException("Synthetic cancellation")
                }
            })
            throw AssertionError("Speech cancellation must propagate")
        } catch (_: CancellationException) {
            assertTrue(("first" to AnnouncementStatus.SKIPPED) in statuses)
        }
        coordinator.drain(object : SpeechSink {
            override suspend fun speak(utteranceId: String, text: String) = utteranceId == "second_1"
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
            override suspend fun speak(utteranceId: String, text: String): Boolean {
                utterances.add(utteranceId)
                authorized = false
                return true
            }
        })
        assertEquals(listOf("payment_1", "test_1"), utterances)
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
            override suspend fun speak(utteranceId: String, text: String): Boolean {
                spoken.add(text)
                return true
            }
        })

        assertEquals(2, spoken.size)
        assertTrue(spoken[0].startsWith(AnnouncementFormatter.SAFE_TEST_PREFIX))
        assertEquals("Thông báo nhận mười nghìn đồng.", spoken[1])
        assertTrue(statuses.contains("3" to AnnouncementStatus.SKIPPED))
        assertTrue(statuses.contains("1" to AnnouncementStatus.COMPLETED))
    }
}
