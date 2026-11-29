package com.example.live

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.audio.LocalTamilTtsEngine
import com.example.audio.LocalVoiceEngineInfo
import com.example.data.AmmaLanguage
import com.example.data.AmmaVoice
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "FreeTierLocalVoiceGw"

/**
 * ₹0 Free-Tier conversation gateway combining:
 *  - **Gemini 3.8 Flash** (`gemini-3.8-flash` via Firebase AI Logic — Billing NOT required)
 *  - **Free Local Tamil Female Voice** (`LocalTamilTtsEngine` — prefers installed Piper Tamil
 *    voices such as Rasa Female, or Android's built-in local `ta-IN` TTS, emitting real 24 kHz
 *    PCM chunks for synchronized 3D & 2.5D lip-sync)
 *  - **Free On-Device Android SpeechRecognizer** (`ta-IN`) for hands-free voice input with
 *    conversation interruption and Tamil transcripts.
 */
class FreeTierLocalVoiceGateway(
    private val context: Context?,
    private val localTts: LocalTamilTtsEngine? = context?.let { LocalTamilTtsEngine(it) }
) : LiveConversationGateway {

    private val _events = MutableSharedFlow<LiveSessionEvent>(extraBufferCapacity = 128)
    override val events: Flow<LiveSessionEvent> = _events.asSharedFlow()

    private val gatewayScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var chatSession: Chat? = null
    private var activeLanguage: AmmaLanguage = AmmaLanguage.TAMIL
    private var activePetName: String = "கண்ணா"
    private var activeResponseJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null

    @Volatile
    private var isConnected: Boolean = false

    @Volatile
    private var isSpeakingTurn: Boolean = false

    @Volatile
    var localVoiceInfo: LocalVoiceEngineInfo = LocalVoiceEngineInfo()
        private set

    // Lazy initialization per Firebase AI Logic best practices (Billing not required for gemini-3.8-flash)
    private val textModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FreeTierModelRegistry.GEMINI_TEXT_FREE_MODEL,
            generationConfig = generationConfig {
                temperature = 0.85f
                maxOutputTokens = 260
            },
            systemInstruction = content {
                text(AmmaPersonaPrompt.buildSystemInstruction(activeLanguage, activePetName))
            }
        )
    }

    override suspend fun connect(
        language: AmmaLanguage,
        voice: AmmaVoice,
        petName: String,
        requestOptions: LiveConnectOptions
    ) {
        disconnect()
        activeLanguage = language
        activePetName = petName

        if (localTts != null) {
            localVoiceInfo = localTts.ensureInitialized()
        }

        // Build fresh multi-turn chat on free-tier gemini-3.8-flash
        val model = Firebase.ai.generativeModel(
            modelName = FreeTierModelRegistry.GEMINI_TEXT_FREE_MODEL,
            generationConfig = generationConfig {
                temperature = 0.85f
                maxOutputTokens = 260
            },
            systemInstruction = content {
                text(AmmaPersonaPrompt.buildSystemInstruction(language, petName))
            }
        )
        chatSession = model.startChat()
        isConnected = true
        _events.tryEmit(LiveSessionEvent.Connected)
        startOnDeviceSpeechRecognition()
    }

    override suspend fun sendAudioChunk(pcm16kBytes: ByteArray) {
        // In local-voice mode, microphone speech-to-text is handled free on-device via SpeechRecognizer.
        // We keep this no-op so AudioRecord capture never incurs cloud audio streaming costs.
    }

    override suspend fun sendUserText(text: String) {
        val trimmed = text.trim()
        if (!isConnected || trimmed.isEmpty()) return
        interruptCurrentTurn()
        launchFreeTierResponseTurn(trimmed)
    }

    override suspend fun triggerOpeningGreeting(language: AmmaLanguage, petName: String) {
        if (!isConnected) return
        val prompt = AmmaPersonaPrompt.buildOpeningGreetingPrompt(language, petName)
        launchFreeTierResponseTurn(prompt)
    }

    override suspend fun disconnect() {
        isConnected = false
        interruptCurrentTurn()
        chatSession = null
        withContext(Dispatchers.Main) {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
        }
    }

    private fun interruptCurrentTurn() {
        activeResponseJob?.cancel()
        activeResponseJob = null
        isSpeakingTurn = false
        localTts?.stopSpeaking()
    }

    private fun launchFreeTierResponseTurn(userMessage: String) {
        activeResponseJob?.cancel()
        activeResponseJob = gatewayScope.launch {
            isSpeakingTurn = true
            pauseSpeechRecognizer()
            val accumulated = StringBuilder()
            try {
                val chat = chatSession ?: textModel.startChat().also { chatSession = it }
                withTimeout(60_000L) {
                    chat.sendMessageStream(userMessage).collect { chunk ->
                        val delta = chunk.text.orEmpty()
                        if (delta.isNotEmpty()) {
                            accumulated.append(delta)
                            _events.tryEmit(LiveSessionEvent.OutputTranscriptDelta(delta))
                        }
                    }
                }

                val fullReply = accumulated.toString().trim()
                if (fullReply.isNotEmpty() && localTts != null) {
                    val pcm24k = localTts.synthesizeToPcm24k(fullReply)
                    if (pcm24k != null && pcm24k.isNotEmpty()) {
                        // Stream 24 kHz PCM slices (4800 bytes = 100ms chunks) for crisp lip-sync
                        val chunkBytes = 4800
                        var offset = 0
                        while (offset < pcm24k.size && isConnected) {
                            val end = (offset + chunkBytes).coerceAtMost(pcm24k.size)
                            _events.tryEmit(
                                LiveSessionEvent.AudioChunk(pcm24k.copyOfRange(offset, end))
                            )
                            offset = end
                        }
                    } else {
                        // Fallback if OEM TTS does not support synthesizeToFile
                        localTts.speakDirectly(fullReply)
                    }
                }
                _events.tryEmit(LiveSessionEvent.TurnComplete)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Free-tier local voice turn failed", e)
                val classified = FreeTierQuotaHandler.classify(e)
                _events.tryEmit(LiveSessionEvent.Error(classified.userMessage))
            } finally {
                isSpeakingTurn = false
                if (isConnected) {
                    delay(250L)
                    resumeSpeechRecognizer()
                }
            }
        }
    }

    private suspend fun startOnDeviceSpeechRecognition() {
        val ctx = context ?: return
        withContext(Dispatchers.Main) {
            if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
                Log.i(TAG, "On-device SpeechRecognizer unavailable; typed Tamil input remains active.")
                return@withContext
            }
            val recognizer = SpeechRecognizer.createSpeechRecognizer(ctx)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() {
                    if (isSpeakingTurn) {
                        interruptCurrentTurn()
                        _events.tryEmit(LiveSessionEvent.Interrupted)
                    }
                }
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit
                override fun onError(error: Int) {
                    if (isConnected && !isSpeakingTurn) {
                        gatewayScope.launch {
                            delay(600L)
                            resumeSpeechRecognizer()
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (spoken.isNotEmpty() && isConnected) {
                        _events.tryEmit(LiveSessionEvent.InputTranscriptDelta(spoken))
                        launchFreeTierResponseTurn(spoken)
                    } else if (isConnected && !isSpeakingTurn) {
                        gatewayScope.launch {
                            delay(300L)
                            resumeSpeechRecognizer()
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            speechRecognizer = recognizer
            resumeSpeechRecognizer()
        }
    }

    private suspend fun pauseSpeechRecognizer() {
        withContext(Dispatchers.Main) {
            runCatching { speechRecognizer?.stopListening() }
        }
    }

    private suspend fun resumeSpeechRecognizer() {
        if (!isConnected || isSpeakingTurn) return
        val localeTag = when (activeLanguage) {
            AmmaLanguage.TAMIL, AmmaLanguage.BILINGUAL -> "ta-IN"
            AmmaLanguage.ENGLISH -> "en-IN"
        }
        withContext(Dispatchers.Main) {
            val recognizer = speechRecognizer ?: return@withContext
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            runCatching { recognizer.startListening(intent) }
        }
    }
}
