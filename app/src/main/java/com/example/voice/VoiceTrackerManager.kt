package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceTrackingState(
    val isListening: Boolean = false,
    val isAvailable: Boolean = true,
    val rmsDb: Float = 0f,
    val recognizedText: String = "",
    val matchedWordIndex: Int = 0,
    val totalWords: Int = 0,
    val confidence: Float = 1.0f,
    val errorMessage: String? = null
)

class VoiceTrackerManager(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var scriptWords: List<String> = emptyList()
    private var scriptWordOffsets: List<Int> = emptyList() // character indices
    private var currentWordIndex = 0
    private var isShouldBeListening = false

    private val _state = MutableStateFlow(VoiceTrackingState())
    val state: StateFlow<VoiceTrackingState> = _state.asStateFlow()

    init {
        val available = SpeechRecognizer.isRecognitionAvailable(context)
        _state.value = _state.value.copy(isAvailable = available)
    }

    fun setScript(content: String) {
        val rawTokens = mutableListOf<String>()
        val offsets = mutableListOf<Int>()

        val regex = Regex("\\b[\\w']+\\b")
        var match = regex.find(content)
        while (match != null) {
            val word = match.value.lowercase(Locale.ROOT)
            // Skip pause markers or markdown headers
            if (!word.startsWith("pause") && !word.all { it.isDigit() }) {
                rawTokens.add(word)
                offsets.add(match.range.first)
            }
            match = match.next()
        }

        scriptWords = rawTokens
        scriptWordOffsets = offsets
        currentWordIndex = 0
        _state.value = _state.value.copy(
            totalWords = rawTokens.size,
            matchedWordIndex = 0
        )
    }

    fun startListening() {
        if (!_state.value.isAvailable) {
            _state.value = _state.value.copy(errorMessage = "Speech recognition not available on this device")
            return
        }

        isShouldBeListening = true
        initRecognizer()
        startRecognizerIntent()
    }

    fun stopListening() {
        isShouldBeListening = false
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {}
        speechRecognizer = null
        _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
    }

    fun seekToWord(index: Int) {
        currentWordIndex = index.coerceIn(0, (scriptWords.size - 1).coerceAtLeast(0))
        _state.value = _state.value.copy(matchedWordIndex = currentWordIndex)
    }

    private fun initRecognizer() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(createListener())
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(errorMessage = "Failed to initialize SpeechRecognizer: ${e.message}")
        }
    }

    private fun startRecognizerIntent() {
        if (!isShouldBeListening) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra("android.speech.extra.DICTATION_MODE", true)
        }
        try {
            speechRecognizer?.startListening(intent)
            _state.value = _state.value.copy(isListening = true, errorMessage = null)
        } catch (e: Exception) {
            _state.value = _state.value.copy(isListening = false, errorMessage = e.message)
        }
    }

    private fun createListener(): RecognitionListener {
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(isListening = true)
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                _state.value = _state.value.copy(rmsDb = rmsdB.coerceAtLeast(0f))
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                // Common transient errors: ERROR_NO_MATCH, ERROR_SPEECH_TIMEOUT, ERROR_SERVER_DISCONNECTED
                // Restart recognition if user still wants to listen
                if (isShouldBeListening) {
                    try {
                        speechRecognizer?.cancel()
                        startRecognizerIntent()
                    } catch (_: Exception) {}
                } else {
                    _state.value = _state.value.copy(isListening = false)
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    processRecognizedSpeech(matches[0])
                }
                if (isShouldBeListening) {
                    startRecognizerIntent()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    processRecognizedSpeech(matches[0])
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    private fun processRecognizedSpeech(text: String) {
        val spokenWords = text.lowercase(Locale.ROOT)
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        if (spokenWords.isEmpty() || scriptWords.isEmpty()) return

        _state.value = _state.value.copy(recognizedText = text)

        // Search window: look ahead 1 to 25 words from currentWordIndex
        val searchStart = currentWordIndex
        val searchEnd = (currentWordIndex + 25).coerceAtMost(scriptWords.size)

        var bestMatchIndex = -1
        var highestScore = 0

        for (i in searchStart until searchEnd) {
            var matchCount = 0
            for (j in spokenWords.indices) {
                val spokenWord = spokenWords[j]
                val scriptIdx = i + j
                if (scriptIdx < scriptWords.size) {
                    val scriptWord = scriptWords[scriptIdx]
                    if (isWordSimilar(spokenWord, scriptWord)) {
                        matchCount++
                    }
                }
            }
            if (matchCount > highestScore) {
                highestScore = matchCount
                bestMatchIndex = i + spokenWords.size - 1
            }
        }

        if (highestScore >= 1 && bestMatchIndex >= currentWordIndex) {
            currentWordIndex = bestMatchIndex.coerceAtMost(scriptWords.size - 1)
            val confidenceScore = (highestScore.toFloat() / spokenWords.size.coerceAtLeast(1)).coerceIn(0.5f, 1f)
            _state.value = _state.value.copy(
                matchedWordIndex = currentWordIndex,
                confidence = confidenceScore
            )
        }
    }

    private fun isWordSimilar(w1: String, w2: String): Boolean {
        if (w1 == w2) return true
        if (w1.length > 3 && w2.length > 3) {
            if (w1.startsWith(w2) || w2.startsWith(w1)) return true
        }
        return false
    }

    fun getCharOffsetForCurrentWord(): Int {
        return if (currentWordIndex in scriptWordOffsets.indices) {
            scriptWordOffsets[currentWordIndex]
        } else 0
    }
}
