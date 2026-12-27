package vn.paymentalert.app.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import vn.paymentalert.engine.speech.SpeechSink
import vn.paymentalert.engine.speech.SpeechVoiceSettings
import java.util.concurrent.atomic.AtomicReference

internal class CallbackSpeechSink(
    private val startPlayback: (String, String, SpeechVoiceSettings?) -> Boolean,
    private val stopPlayback: () -> Unit,
) : SpeechSink {
    private data class Utterance(val id: String, val completion: CompletableDeferred<Boolean>)
    private val active = AtomicReference<Utterance?>()

    override fun start(utteranceId: String, text: String) = start(utteranceId, text, null)

    override fun start(utteranceId: String, text: String, voice: SpeechVoiceSettings?): Deferred<Boolean> {
        val utterance = Utterance(utteranceId, CompletableDeferred())
        check(active.compareAndSet(null, utterance))
        if (!startPlayback(utteranceId, text, voice)) finish(utteranceId, false)
        return utterance.completion
    }

    fun finish(utteranceId: String?, success: Boolean) {
        val utterance = active.get() ?: return
        if (utterance.id == utteranceId && active.compareAndSet(utterance, null)) {
            utterance.completion.complete(success)
        }
    }

    override fun stop() {
        val utterance = active.getAndSet(null)
        try {
            stopPlayback()
        } finally {
            utterance?.completion?.complete(false)
        }
    }
}
