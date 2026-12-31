package vn.paymentalert.app

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.paymentalert.app.data.local.AppPreferences
import vn.paymentalert.app.service.CallbackSpeechSink
import vn.paymentalert.engine.model.AnnouncementStatus
import vn.paymentalert.engine.speech.AnnouncementFormatter
import vn.paymentalert.engine.speech.SpeechItem
import vn.paymentalert.engine.speech.SpeechQueueCoordinator

@OptIn(ExperimentalCoroutinesApi::class)
class SpeechCancellationIntegrationTest {
    @Test
    fun pauseIsScopedToTheSignedInAccountWithLegacyFallback() {
        val prefs = AppPreferences(
            announcementsPaused = true,
            announcementsPausedByUid = mapOf("resumed" to false, "paused" to true),
        )
        assertFalse(prefs.announcementsPausedFor("resumed"))
        assertTrue(prefs.announcementsPausedFor("paused"))
        assertTrue(prefs.announcementsPausedFor("legacy"))
    }

    @Test
    fun sourceAuthorizationIsRecheckedBeforeAQueuedPaymentSpeaks() = runTest {
        val starts = mutableListOf<String>()
        val statuses = mutableListOf<Pair<String, AnnouncementStatus>>()
        val sink = CallbackSpeechSink({ id, _, _ -> starts.add(id) }, {})
        val queue = SpeechQueueCoordinator { id, _, status -> statuses.add(id to status) }
        var secondBankAllowed = true

        queue.enqueue(SpeechItem("first", "Đã nhận một trăm nghìn đồng.", false))
        queue.enqueue(SpeechItem("second", "Đã nhận hai trăm nghìn đồng.", false, stillCurrent = { secondBankAllowed }))
        val drain = launch { queue.drain(sink) }
        runCurrent()
        secondBankAllowed = false
        sink.finish(starts.single(), true)
        drain.join()
        assertEquals(1, starts.size)
        assertTrue(("first" to AnnouncementStatus.COMPLETED) in statuses)
        assertTrue(("second" to AnnouncementStatus.SKIPPED) in statuses)
    }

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
