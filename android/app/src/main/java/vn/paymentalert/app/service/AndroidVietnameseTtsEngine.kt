package vn.paymentalert.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import vn.paymentalert.engine.speech.SpeechSink
import java.util.concurrent.atomic.AtomicReference

data class TtsStatus(
    val initialized: Boolean = false,
    val vietnameseAvailable: Boolean = false,
    val lastError: String? = null,
)

internal fun isInstalledOfflineVietnameseVoice(language: String, requiresNetwork: Boolean, isInstalled: Boolean): Boolean =
    language == "vi" && !requiresNetwork && isInstalled

class AndroidVietnameseTtsEngine(private val context: Context) : SpeechSink {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    @Volatile private var tts: TextToSpeech? = null
    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f

    private val _status = MutableStateFlow(TtsStatus())
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    private data class ActiveFocus(val utteranceId: String, val request: AudioFocusRequest)
    private val activeFocus = AtomicReference<ActiveFocus?>()
    private val playback = CallbackSpeechSink(::startPlayback, ::stopPlayback)

    fun initialize() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { initCode ->
            if (initCode != TextToSpeech.SUCCESS) {
                _status.value = TtsStatus(
                    initialized = false,
                    vietnameseAvailable = false,
                    lastError = "Không thể khởi tạo Text-to-Speech trên thiết bị.",
                )
                return@TextToSpeech
            }
            val instance = tts ?: return@TextToSpeech
            val viOk = instance.voices.orEmpty()
                .filter { it.isOfflineVietnamese() }
                .sortedByDescending { it.locale.country == "VN" }
                .any { voice -> instance.setVoice(voice) == TextToSpeech.SUCCESS }
            instance.setSpeechRate(speechRate)
            instance.setPitch(speechPitch)
            instance.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) {
                    finish(utteranceId, true)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    finish(utteranceId, false)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    finish(utteranceId, false)
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId, false)
            })
            _status.value = TtsStatus(
                initialized = true,
                vietnameseAvailable = viOk,
                lastError = if (viOk) null else "Hãy cài giọng đọc tiếng Việt ngoại tuyến trên thiết bị.",
            )
        }
    }

    fun updateVoiceSettings(rate: Float, pitch: Float) {
        speechRate = rate.coerceIn(0.6f, 1.8f)
        speechPitch = pitch.coerceIn(0.7f, 1.5f)
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
    }

    override fun start(utteranceId: String, text: String) = playback.start(utteranceId, text)

    override fun stop() = playback.stop()

    private fun startPlayback(utteranceId: String, text: String): Boolean {
        val instance = tts ?: run {
            initialize()
            return false
        }
        if (!_status.value.vietnameseAvailable || instance.voice?.isOfflineVietnamese() != true) return false

        activeFocus.set(ActiveFocus(utteranceId, requestTransientAudioFocus()))
        val started = instance.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId) == TextToSpeech.SUCCESS
        if (!started) releaseFocus(utteranceId)
        return started
    }

    private fun finish(utteranceId: String?, success: Boolean) {
        releaseFocus(utteranceId)
        playback.finish(utteranceId, success)
    }

    private fun releaseFocus(utteranceId: String?) {
        val current = activeFocus.get() ?: return
        if (current.utteranceId == utteranceId && activeFocus.compareAndSet(current, null)) {
            audioManager.abandonAudioFocusRequest(current.request)
        }
    }

    private fun stopPlayback() {
        val instance = tts
        try {
            if (instance?.stop() == TextToSpeech.ERROR) {
                instance.shutdown()
                tts = null
                _status.value = TtsStatus()
                initialize()
            }
        } finally {
            activeFocus.getAndSet(null)?.let { audioManager.abandonAudioFocusRequest(it.request) }
        }
    }

    private fun Voice.isOfflineVietnamese(): Boolean =
        isInstalledOfflineVietnameseVoice(
            locale.language,
            isNetworkConnectionRequired,
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in features.orEmpty(),
        )

    private fun requestTransientAudioFocus(): AudioFocusRequest {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .build()
        audioManager.requestAudioFocus(req)
        return req
    }

    fun getMediaVolumePercent(): Int {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (current * 100) / max
    }

}
