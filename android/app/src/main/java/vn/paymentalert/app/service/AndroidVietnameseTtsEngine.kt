package vn.paymentalert.app.service

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import vn.paymentalert.engine.speech.SpeechSink
import vn.paymentalert.engine.speech.SpeechVoiceSettings
import java.util.concurrent.atomic.AtomicReference
import java.util.Locale

enum class TtsReadiness(val messageVi: String) {
    INITIALIZING("Đang khởi tạo giọng đọc…"),
    READY("Giọng tiếng Việt ngoại tuyến đã sẵn sàng."),
    ENGINE_NOT_AVAILABLE("Hãy cài công cụ chuyển văn bản thành giọng nói trong Android."),
    LANGUAGE_UNSUPPORTED("Công cụ hiện tại chưa hỗ trợ tiếng Việt."),
    VOICE_DATA_MISSING("Hãy tải dữ liệu giọng đọc tiếng Việt trong cài đặt Android."),
    OFFLINE_VOICE_UNAVAILABLE("Hãy chọn giọng tiếng Việt có thể phát ngoại tuyến."),
    INITIALIZATION_FAILED("Không thể khởi tạo công cụ giọng đọc. Hãy kiểm tra cài đặt Android."),
}

data class TtsStatus(
    val readiness: TtsReadiness = TtsReadiness.INITIALIZING,
) {
    val initialized get() = readiness in setOf(
        TtsReadiness.READY, TtsReadiness.LANGUAGE_UNSUPPORTED, TtsReadiness.VOICE_DATA_MISSING,
        TtsReadiness.OFFLINE_VOICE_UNAVAILABLE,
    )
    val vietnameseAvailable get() = readiness == TtsReadiness.READY
    val lastError get() = readiness.messageVi.takeIf { readiness != TtsReadiness.READY }
}

internal fun isInstalledOfflineVietnameseVoice(language: String, requiresNetwork: Boolean, isInstalled: Boolean): Boolean =
    language == "vi" && !requiresNetwork && isInstalled

internal fun hasPlaybackFocus(result: Int): Boolean = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED

class AndroidVietnameseTtsEngine(private val context: Context) : SpeechSink {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE)
            }
        }
        .build()
    @Volatile private var tts: TextToSpeech? = null
    private val handler = Handler(Looper.getMainLooper())
    private var initialization = 0
    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f

    private val _status = MutableStateFlow(TtsStatus())
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    private data class ActiveFocus(val utteranceId: String, val request: AudioFocusRequest)
    private val activeFocus = AtomicReference<ActiveFocus?>()
    private val playback = CallbackSpeechSink(::startPlayback, ::stopPlayback)

    @Synchronized
    fun initialize() {
        if (tts != null) return
        val engines = context.packageManager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
        if (engines.isEmpty()) {
            _status.value = TtsStatus(TtsReadiness.ENGINE_NOT_AVAILABLE)
            return
        }
        _status.value = TtsStatus()
        val generation = ++initialization
        tts = TextToSpeech(context.applicationContext) { initCode ->
            handler.post { finishInitialization(generation, initCode) }
        }
        handler.postDelayed({ finishInitialization(generation, TextToSpeech.ERROR) }, 10_000L)
    }

    @Synchronized
    private fun finishInitialization(generation: Int, initCode: Int) {
        if (generation != initialization || _status.value.readiness != TtsReadiness.INITIALIZING) return
        val instance = tts ?: return
        if (initCode != TextToSpeech.SUCCESS) {
            instance.shutdown()
            tts = null
            _status.value = TtsStatus(TtsReadiness.INITIALIZATION_FAILED)
            return
        }
        val language = instance.isLanguageAvailable(Locale.forLanguageTag("vi-VN"))
        val viOk = instance.voices.orEmpty()
            .filter { it.isOfflineVietnamese() }
            .sortedByDescending { it.locale.country == "VN" }
            .any { voice -> instance.setVoice(voice) == TextToSpeech.SUCCESS }
        instance.setSpeechRate(speechRate)
        instance.setPitch(speechPitch)
        instance.setAudioAttributes(audioAttributes)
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
        _status.value = TtsStatus(vietnameseReadiness(viOk, language))
    }

    @Synchronized
    fun reloadAfterSettings() {
        stop()
        tts?.shutdown()
        tts = null
        initialize()
    }

    @Synchronized
    fun updateVoiceSettings(rate: Float, pitch: Float) {
        speechRate = rate.coerceIn(0.6f, 1.8f)
        speechPitch = pitch.coerceIn(0.7f, 1.5f)
        tts?.setSpeechRate(speechRate)
        tts?.setPitch(speechPitch)
    }

    override fun start(utteranceId: String, text: String) = playback.start(utteranceId, text)

    override fun start(utteranceId: String, text: String, voice: SpeechVoiceSettings?) =
        playback.start(utteranceId, text, voice)

    override fun stop() = playback.stop()

    @Synchronized
    private fun startPlayback(utteranceId: String, text: String, voice: SpeechVoiceSettings?): Boolean {
        val instance = tts ?: run {
            initialize()
            return false
        }
        if (!_status.value.vietnameseAvailable || instance.voice?.isOfflineVietnamese() != true) return false

        val focusRequest = requestTransientAudioFocus(utteranceId) ?: return false
        activeFocus.set(ActiveFocus(utteranceId, focusRequest))
        val started = try {
            instance.setSpeechRate(voice?.rate?.coerceIn(0.6f, 1.8f) ?: speechRate)
            instance.setPitch(voice?.pitch?.coerceIn(0.7f, 1.5f) ?: speechPitch)
            instance.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId) == TextToSpeech.SUCCESS
        } finally {
            if (voice != null) {
                instance.setSpeechRate(speechRate)
                instance.setPitch(speechPitch)
            }
        }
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

    @Synchronized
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

    private fun requestTransientAudioFocus(utteranceId: String): AudioFocusRequest? {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(audioAttributes)
            .setOnAudioFocusChangeListener({ focus ->
                if (focus == AudioManager.AUDIOFOCUS_LOSS || focus == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    stopOnFocusLoss(utteranceId)
                }
            }, handler)
            .build()
        return req.takeIf { hasPlaybackFocus(audioManager.requestAudioFocus(it)) }
    }

    @Synchronized
    private fun stopOnFocusLoss(utteranceId: String) {
        if (activeFocus.get()?.utteranceId == utteranceId) stop()
    }

    fun getMediaVolumePercent(): Int {
        val stream = audioAttributes.volumeControlStream
        val current = audioManager.getStreamVolume(stream)
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        return (current * 100) / max
    }

}

internal fun vietnameseReadiness(offlineVoiceSelected: Boolean, language: Int): TtsReadiness = when {
    offlineVoiceSelected -> TtsReadiness.READY
    language == TextToSpeech.LANG_MISSING_DATA -> TtsReadiness.VOICE_DATA_MISSING
    language == TextToSpeech.LANG_NOT_SUPPORTED -> TtsReadiness.LANGUAGE_UNSUPPORTED
    else -> TtsReadiness.OFFLINE_VOICE_UNAVAILABLE
}
