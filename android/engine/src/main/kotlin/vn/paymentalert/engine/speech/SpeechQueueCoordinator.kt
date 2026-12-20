package vn.paymentalert.engine.speech

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import vn.paymentalert.engine.model.AnnouncementStatus

data class SpeechItem(
    val id: String,
    val text: String,
    val isTest: Boolean,
    val repeatCount: Int = 1,
)

interface SpeechSink {
    /**
     * Speaks a single utterance synchronously or suspends until finished.
     * Returns true on success, false on error.
     */
    suspend fun speak(utteranceId: String, text: String): Boolean
}

/**
 * Bounded, sequential speech queue with overflow protection and status callbacks.
 */
class SpeechQueueCoordinator(
    private val maxQueueSize: Int = 20,
    private val canSpeak: suspend (SpeechItem) -> Boolean = { true },
    private val onStatusChange: (id: String, isTest: Boolean, status: AnnouncementStatus) -> Unit = { _, _, _ -> },
) {
    private val mutex = Mutex()
    private val queue = ArrayDeque<SpeechItem>()
    private var draining = false

    suspend fun enqueue(item: SpeechItem): Boolean {
        if (item.text.isBlank()) return false
        val safeText = if (item.isTest && !item.text.startsWith(AnnouncementFormatter.SAFE_TEST_PREFIX)) {
            "${AnnouncementFormatter.SAFE_TEST_PREFIX} ${item.text}"
        } else {
            item.text
        }
        val normalized = item.copy(
            text = safeText,
            repeatCount = item.repeatCount.coerceIn(1, 3),
        )
        return mutex.withLock {
            if (queue.size >= maxQueueSize) {
                onStatusChange(normalized.id, normalized.isTest, AnnouncementStatus.SKIPPED)
                return@withLock false
            }
            queue.addLast(normalized)
            onStatusChange(normalized.id, normalized.isTest, AnnouncementStatus.QUEUED)
            true
        }
    }

    suspend fun drain(sink: SpeechSink) {
        val shouldStart = mutex.withLock {
            if (draining) false else {
                draining = true
                true
            }
        }
        if (!shouldStart) return

        var ownsDrain = true
        try {
            while (true) {
                val next = mutex.withLock {
                    queue.removeFirstOrNull() ?: run {
                        draining = false
                        ownsDrain = false
                        null
                    }
                } ?: break
                var status = AnnouncementStatus.COMPLETED
                for (attempt in 1..next.repeatCount) {
                    if (!canSpeak(next)) {
                        status = AnnouncementStatus.SKIPPED
                        break
                    }
                    if (attempt == 1) onStatusChange(next.id, next.isTest, AnnouncementStatus.SPEAKING)
                    val ok = try {
                        sink.speak("${next.id}_$attempt", next.text)
                    } catch (cancelled: CancellationException) {
                        onStatusChange(next.id, next.isTest, AnnouncementStatus.SKIPPED)
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }
                    if (!ok) {
                        status = AnnouncementStatus.FAILED
                        break
                    }
                }
                onStatusChange(next.id, next.isTest, status)
            }
        } finally {
            if (ownsDrain) withContext(NonCancellable) {
                mutex.withLock { draining = false }
            }
        }
    }

    suspend fun clear() {
        mutex.withLock {
            while (queue.isNotEmpty()) {
                val dropped = queue.removeFirst()
                onStatusChange(dropped.id, dropped.isTest, AnnouncementStatus.SKIPPED)
            }
        }
    }

    suspend fun pendingCount(): Int = mutex.withLock { queue.size }
}
