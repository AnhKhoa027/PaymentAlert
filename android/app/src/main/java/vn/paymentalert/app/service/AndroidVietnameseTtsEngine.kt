package vn.paymentalert.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import vn.paymentalert.engine.speech.SpeechSink

data class TtsStatus(
    val initialized: Boolean = false,
    val vietnameseAvailable: Boolean = false,
    val lastError: String? = null,
)

internal fun isInstalledOfflineVietnameseVoice(language: String, requiresNetwork: Boolean, isInstalled: Boolean): Boolean =
    language == "vi" && !requiresNetwork && isInstalled

class AndroidVietnameseTtsEngine(private val context: Context) : SpeechSink {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var tts: TextToSpeech? = null
    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.0f

    private val _status = MutableStateFlow(TtsStatus())
    val status: StateFlow<TtsStatus> = _status.asStateFlow()

    @Volatile
    private var activeDeferred: CompletableDeferred<Boolean>? = null

    @Volatile
    private var activeUtteranceId: String? = null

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
                    if (utteranceId == activeUtteranceId) {
                        activeDeferred?.complete(true)
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == activeUtteranceId) {
                        activeDeferred?.complete(false)
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (utteranceId == activeUtteranceId) {
                        activeDeferred?.complete(false)
                    }
                }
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

    override suspend fun speak(utteranceId: String, text: String): Boolean {
        val instance = tts ?: run {
            initialize()
            return false
        }
        if (!_status.value.vietnameseAvailable || instance.voice?.isOfflineVietnamese() != true) return false

        val deferred = CompletableDeferred<Boolean>()
        activeUtteranceId = utteranceId
        activeDeferred = deferred

        val focusRequest = requestTransientAudioFocus()
        var started = false
        return try {
            val result = instance.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            started = result == TextToSpeech.SUCCESS
            if (!started) {
                false
            } else {
                withTimeoutOrNull(15_000L) { deferred.await() } ?: false
            }
        } finally {
            if (activeUtteranceId == utteranceId) {
                activeUtteranceId = null
                activeDeferred = null
                if (started && !deferred.isCompleted) instance.stop()
            }
            abandonAudioFocus(focusRequest)
        }
    }

    private fun Voice.isOfflineVietnamese(): Boolean =
        isInstalledOfflineVietnameseVoice(
            locale.language,
            isNetworkConnectionRequired,
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in features.orEmpty(),
        )

    private fun requestTransientAudioFocus(): AudioFocusRequest? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .build()
            audioManager.requestAudioFocus(req)
            req
        } else {
            null
        }
    }

    private fun abandonAudioFocus(request: AudioFocusRequest?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
            audioManager.abandonAudioFocusRequest(request)
        }
    }

    fun getMediaVolumePercent(): Int {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (current * 100) / max
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _status.value = TtsStatus()
    }
}
