package vn.paymentalert.engine.speech

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.withTimeoutOrNull
import vn.paymentalert.engine.model.AnnouncementStatus

data class SpeechVoiceSettings(val rate: Float, val pitch: Float)

data class SpeechItem(
    val id: String,
    val text: String,
    val isTest: Boolean,
    val repeatCount: Int = 1,
    val voice: SpeechVoiceSettings? = null,
    val stillCurrent: () -> Boolean = { true },
)

interface SpeechSink {
    /** Starts the platform call synchronously. The returned result completes when playback finishes. */
    fun start(utteranceId: String, text: String): Deferred<Boolean>
    fun start(utteranceId: String, text: String, voice: SpeechVoiceSettings?): Deferred<Boolean> =
        start(utteranceId, text)
    fun stop()
}

/** Serializes authorization, platform start and cancellation. Playback completes outside the lock. */
class SpeechQueueCoordinator(
    private val maxQueueSize: Int = 20,
    private val canSpeak: (SpeechItem) -> Boolean = { true },
    private val onStatusChange: (id: String, isTest: Boolean, status: AnnouncementStatus) -> Unit = { _, _, _ -> },
) {
    private val lock = Any()
    private val queue = ArrayDeque<SpeechItem>()
    private var draining = false
    private var activeSink: SpeechSink? = null
    private var epoch = 0L
    private var nextUtterance = 0L

    fun generation(): Long = synchronized(lock) { epoch }

    fun enqueue(item: SpeechItem, generation: Long = generation()): Boolean = synchronized(lock) {
        if (item.text.isBlank() || generation != epoch || !item.stillCurrent() || queue.size >= maxQueueSize) {
            status(item, AnnouncementStatus.SKIPPED)
            return false
        }
        val safeText = if (item.isTest && !item.text.startsWith(AnnouncementFormatter.SAFE_TEST_PREFIX)) {
            "${AnnouncementFormatter.SAFE_TEST_PREFIX} ${item.text}"
        } else item.text
        queue.addLast(item.copy(text = safeText, repeatCount = item.repeatCount.coerceIn(1, 3)))
        status(item, AnnouncementStatus.QUEUED)
        true
    }

    suspend fun drain(sink: SpeechSink) {
        synchronized(lock) {
            if (draining) return
            draining = true
        }
        var ownsDrain = true
        try {
            while (true) {
                val (item, generation) = synchronized(lock) {
                    val item = queue.removeFirstOrNull()
                    if (item == null) {
                        draining = false
                        ownsDrain = false
                        return
                    }
                    item to epoch
                }
                val result = try {
                    play(item, generation, sink)
                } catch (cancelled: CancellationException) {
                    synchronized(lock) {
                        activeSink?.stop()
                        activeSink = null
                        status(item, AnnouncementStatus.SKIPPED)
                    }
                    throw cancelled
                }
                synchronized(lock) {
                    status(item, if (generation == epoch) result else AnnouncementStatus.SKIPPED)
                }
            }
        } finally {
            if (ownsDrain) synchronized(lock) { draining = false }
        }
    }

    private suspend fun play(item: SpeechItem, generation: Long, sink: SpeechSink): AnnouncementStatus {
        repeat(item.repeatCount) { attempt ->
            val playback = synchronized(lock) {
                if (generation != epoch || !item.stillCurrent() || !canSpeak(item)) return AnnouncementStatus.SKIPPED
                if (attempt == 0) status(item, AnnouncementStatus.SPEAKING)
                try {
                    sink.start("utterance_${++nextUtterance}", item.text, item.voice).also { activeSink = sink }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    sink.stop()
                    return AnnouncementStatus.FAILED
                }
            }
            val completed = withTimeoutOrNull(15_000L) { playback.await() }
            synchronized(lock) {
                if (generation != epoch) return AnnouncementStatus.SKIPPED
                if (completed == null) activeSink?.stop()
                activeSink = null
            }
            if (completed != true) return AnnouncementStatus.FAILED
        }
        return AnnouncementStatus.COMPLETED
    }

    fun cancel() = synchronized(lock) {
        epoch++
        val sink = activeSink
        activeSink = null
        while (queue.isNotEmpty()) status(queue.removeFirst(), AnnouncementStatus.SKIPPED)
        sink?.stop()
    }

    private fun status(item: SpeechItem, status: AnnouncementStatus) =
        onStatusChange(item.id, item.isTest, status)
}
