package vn.paymentalert.app

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.service.CallbackSpeechSink
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechItem
import vn.paymentalert.engine.speech.SpeechQueueCoordinator

@OptIn(ExperimentalCoroutinesApi::class)
class SpeechCancellationIntegrationTest {
    @Test
    fun stalePlatformCallbacksCannotCompleteAReadStartedAfterCancellation() = runTest {
        val starts = mutableListOf<Pair<String, String>>()
        val statuses = mutableListOf<Pair<String, AnnouncementStatus>>()
        var stops = 0
        val sink = CallbackSpeechSink({ id, text, _ -> starts.add(id to text) }, { stops++ })
        val queue = SpeechQueueCoordinator { id, _, status -> statuses.add(id to status) }
        queue.enqueue(SpeechItem("old", "Đọc thử cũ", true))
        queue.enqueue(SpeechItem("waiting", "Đọc thử đang chờ", true))
        val firstDrain = launch { queue.drain(sink) }
        runCurrent()
        queue.cancel()
        assertEquals(1, stops)
        firstDrain.join()
        assertTrue(("waiting" to AnnouncementStatus.SKIPPED) in statuses)

        queue.enqueue(SpeechItem("new", "Đọc thử mới", true))
        val secondDrain = launch { queue.drain(sink) }
        runCurrent()
        assertEquals(2, starts.size)
        assertTrue(starts.last().second.startsWith(AnnouncementFormatter.SAFE_TEST_PREFIX))
        sink.finish(starts.first().first, true)
        runCurrent()
        assertFalse(secondDrain.isCompleted)
        sink.finish(starts.last().first, true)
        secondDrain.join()
        assertTrue(("new" to AnnouncementStatus.COMPLETED) in statuses)
    }
}
