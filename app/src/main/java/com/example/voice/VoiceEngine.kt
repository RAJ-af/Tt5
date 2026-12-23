package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.core.PresenceMode
import com.example.core.VoiceLanguage
import com.example.data.PronunciationEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.os.SystemClock
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "VoiceEngine"

data class VoiceStatus(
    val listening: Boolean = false,
    val speaking: Boolean = false,
    val partialTranscript: String = "",
    val ttsReady: Boolean = false,
    val recognizerAvailable: Boolean = false,
    val providerLabel: String = "Android SpeechRecognizer / TTS (Fallback)",
    val lastError: String? = null,
)

class VoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var currentLanguage: VoiceLanguage = VoiceLanguage.HINGLISH
    private val utteranceStartMs = ConcurrentHashMap<String, Long>()
    private val utteranceCallbacks = ConcurrentHashMap<String, (Long, String) -> Unit>()

    private val _status = MutableStateFlow(
        VoiceStatus(recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(appContext))
    )
    val status: StateFlow<VoiceStatus> = _status.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext) { initCode ->
                val ready = initCode == TextToSpeech.SUCCESS
                if (ready) {
                    applyLocale(currentLanguage)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _status.value = _status.value.copy(speaking = true)
                            if (utteranceId != null) {
                                val started = utteranceStartMs.remove(utteranceId)
                                val cb = utteranceCallbacks.remove(utteranceId)
                                if (started != null && cb != null) {
                                    cb((SystemClock.elapsedRealtime() - started).coerceAtLeast(1L), "OK")
                                }
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            _status.value = _status.value.copy(speaking = false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _status.value = _status.value.copy(speaking = false)
                            if (utteranceId != null) {
                                utteranceStartMs.remove(utteranceId)
                                val cb = utteranceCallbacks.remove(utteranceId)
                                cb?.invoke(0L, "ERROR")
                            }
                        }
                    })
                }
                _status.value = _status.value.copy(ttsReady = ready)
            }
        } catch (e: Exception) {
            Log.w(TAG, "TTS init failed: ${e.message}")
            _status.value = _status.value.copy(lastError = "Speech synthesis unavailable on this device.")
        }
    }

    fun applyLocale(language: VoiceLanguage) {
        currentLanguage = language
        val locale = Locale.forLanguageTag(language.localeTag)
        try {
            val result = tts?.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.ENGLISH)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed applying TTS locale: ${e.message}")
        }
    }

    fun startListening(
        language: VoiceLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        // Barge-in: immediately interrupt ongoing speech when owner starts talking.
        stopSpeaking()

        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            val msg = "Speech recognition service is not available on this device. Use text input."
            _status.value = _status.value.copy(recognizerAvailable = false, lastError = msg)
            onError(msg)
            return
        }

        try {
            recognizer?.destroy()
            val instance = SpeechRecognizer.createSpeechRecognizer(appContext)
            recognizer = instance
            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _status.value = _status.value.copy(listening = true, partialTranscript = "", lastError = null)
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _status.value = _status.value.copy(listening = false)
                }

                override fun onError(error: Int) {
                    val readable = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice network unavailable"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech matched — try again"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
                        else -> "Voice input interrupted ($error)"
                    }
                    _status.value = _status.value.copy(listening = false, partialTranscript = "", lastError = readable)
                    onError(readable)
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    _status.value = _status.value.copy(listening = false, partialTranscript = "")
                    if (text.isNotBlank()) onResult(text)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    _status.value = _status.value.copy(partialTranscript = partial)
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            instance.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            val msg = "Unable to start microphone input."
            _status.value = _status.value.copy(listening = false, lastError = msg)
            onError(msg)
        }
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
        }
        _status.value = _status.value.copy(listening = false, partialTranscript = "")
    }

    fun speak(
        text: String,
        voiceEnabled: Boolean,
        presenceMode: PresenceMode,
        language: VoiceLanguage,
        dictionary: List<PronunciationEntry>,
        onLatencyMeasured: ((Long, String) -> Unit)? = null,
    ) {
        if (!voiceEnabled || presenceMode.suppressSpeech || text.isBlank()) return
        if (!_status.value.ttsReady) {
            onLatencyMeasured?.invoke(0L, "ERROR")
            return
        }
        applyLocale(language)
        val processed = applyPronunciationDictionary(text, dictionary)
        val utteranceId = UUID.randomUUID().toString()
        if (onLatencyMeasured != null) {
            utteranceStartMs[utteranceId] = SystemClock.elapsedRealtime()
            utteranceCallbacks[utteranceId] = onLatencyMeasured
        }
        try {
            tts?.setSpeechRate(1.02f)
            val code = tts?.speak(processed, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            if (code != TextToSpeech.SUCCESS) {
                utteranceStartMs.remove(utteranceId)
                utteranceCallbacks.remove(utteranceId)?.invoke(0L, "ERROR")
            }
        } catch (e: Exception) {
            utteranceStartMs.remove(utteranceId)
            utteranceCallbacks.remove(utteranceId)?.invoke(0L, "ERROR")
            Log.w(TAG, "TTS speak failed: ${e.message}")
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        _status.value = _status.value.copy(speaking = false)
    }

    private fun applyPronunciationDictionary(text: String, entries: List<PronunciationEntry>): String {
        var output = text
        for (entry in entries) {
            if (entry.term.isNotBlank() && entry.spokenAs.isNotBlank()) {
                output = output.replace(
                    Regex("\\b${Regex.escape(entry.term)}\\b", RegexOption.IGNORE_CASE),
                    entry.spokenAs
                )
            }
        }
        return output
    }

    fun release() {
        stopListening()
        stopSpeaking()
        try {
            recognizer?.destroy()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        recognizer = null
        tts = null
    }
}
