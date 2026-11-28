package com.vdhsn.saff.launcher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

sealed interface VoiceEvent {
    data class Partial(val text: String) : VoiceEvent
    data class Final(val text: String) : VoiceEvent
    /** Microphone loudness, 0..1. */
    data class Level(val level: Float) : VoiceEvent
    /** Nothing was recognized or the recognizer failed. */
    data object Failed : VoiceEvent
}

/** Maps the recognizer's dB reading (about -2..10) to 0..1. */
fun voiceLevel(rmsDb: Float) = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)

interface VoiceService {
    /** Whether the device has a speech recognizer. */
    fun available(): Boolean
    /** Listens while collected, emitting levels and partial text, and ends after one [VoiceEvent.Final] or [VoiceEvent.Failed]. Needs the microphone permission. */
    fun listen(): Flow<VoiceEvent>
}

class SpeechVoiceService(private val context: Context) : VoiceService {
    override fun available() = SpeechRecognizer.isRecognitionAvailable(context)

    override fun listen(): Flow<VoiceEvent> = callbackFlow {
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onRmsChanged(rmsdB: Float) { trySend(VoiceEvent.Level(voiceLevel(rmsdB))) }
            override fun onPartialResults(partialResults: Bundle) { text(partialResults)?.let { trySend(VoiceEvent.Partial(it)) } }
            override fun onResults(results: Bundle) {
                trySend(text(results)?.let { VoiceEvent.Final(it) } ?: VoiceEvent.Failed)
                close()
            }
            override fun onError(error: Int) {
                trySend(VoiceEvent.Failed)
                close()
            }
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        recognizer.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
        )
        awaitClose { recognizer.destroy() }
    }

    private fun text(results: Bundle) = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
}
