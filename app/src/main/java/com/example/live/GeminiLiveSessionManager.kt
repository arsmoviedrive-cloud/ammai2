package com.example.live

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.MediaRecorder
import android.util.Log
import com.example.data.AmmaAvatarEngine
import com.example.data.AmmaLanguage
import com.example.data.AmmaVoice
import com.example.data.AmmaVoiceEngine
import com.example.data.VertexAvatarSource
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiLiveManager"

/**
 * Additional connection options specifying avatar engine and optional mother photograph reference.
 */
data class LiveConnectOptions(
    val avatarEngine: AmmaAvatarEngine = AmmaAvatarEngine.FIREBASE_MESH,
    val voiceEngine: AmmaVoiceEngine = AmmaVoiceEngine.GEMINI_LIVE_FREE,
    val vertexAvatarSource: VertexAvatarSource = VertexAvatarSource.CUSTOM_MOTHER_PHOTO,
    val prebuiltAvatarName: String = "Ben",
    val motherPortraitBitmap: Bitmap? = null
)

/**
 * Events emitted by an active Gemini Live bidirectional voice or video avatar session.
 */
sealed interface LiveSessionEvent {
    data object Connected : LiveSessionEvent
    data class AudioChunk(val pcm24kBytes: ByteArray) : LiveSessionEvent
    data class VideoChunk(val bytes: ByteArray, val mimeType: String) : LiveSessionEvent
    data class VideoFrame(val bitmap: Bitmap) : LiveSessionEvent
    data class InputTranscriptDelta(val text: String) : LiveSessionEvent
    data class OutputTranscriptDelta(val text: String) : LiveSessionEvent
    data object TurnComplete : LiveSessionEvent
    data object Interrupted : LiveSessionEvent
    data class Error(val message: String) : LiveSessionEvent
    data object Closed : LiveSessionEvent
}

/**
 * Clean interface for the Gemini Live API gateway so ViewModels remain easily testable.
 */
interface LiveConversationGateway {
    val events: Flow<LiveSessionEvent>

    /**
     * True when the gateway manages its own full-duplex Android microphone & speaker audio
     * (e.g. Firebase AI Logic `LiveSession.startAudioConversation()`), so the ViewModel should
     * not open a duplicate `AudioRecord`/`AudioTrack`.
     */
    val managesNativeAudio: Boolean
        get() = false

    suspend fun connect(
        language: AmmaLanguage,
        voice: AmmaVoice,
        petName: String,
        requestOptions: LiveConnectOptions = LiveConnectOptions()
    )

    suspend fun sendAudioChunk(pcm16kBytes: ByteArray)
    suspend fun sendUserText(text: String)
    suspend fun triggerOpeningGreeting(language: AmmaLanguage, petName: String)
    suspend fun setMicMuted(muted: Boolean) {}
    suspend fun disconnect()
}

/**
 * Routes live sessions seamlessly between:
 *  1. Firebase AI Logic (`gemini-3.1-flash-live-preview` free tier via `startAudioConversation()`)
 *  2. ₹0 Free Local Tamil Voice (`FreeTierLocalVoiceGateway`: `gemini-3.8-flash` free tier + Piper / Android TTS)
 *  3. Optional external Vertex AI Video gateway (only if explicitly configured & selected)
 */
class CompositeLiveConversationGateway(
    private val firebaseGateway: LiveConversationGateway = FirebaseGeminiLiveGateway(),
    private val localVoiceGateway: LiveConversationGateway = FreeTierLocalVoiceGateway(context = null),
    private val vertexGateway: LiveConversationGateway = VertexLiveVideoGateway()
) : LiveConversationGateway {

    @Volatile
    private var activeGateway: LiveConversationGateway = firebaseGateway

    override val events: Flow<LiveSessionEvent> = merge(
        firebaseGateway.events,
        localVoiceGateway.events,
        vertexGateway.events
    )

    override val managesNativeAudio: Boolean
        get() = activeGateway.managesNativeAudio

    override suspend fun connect(
        language: AmmaLanguage,
        voice: AmmaVoice,
        petName: String,
        requestOptions: LiveConnectOptions
    ) {
        disconnect()
        val chosen = when {
            requestOptions.voiceEngine == AmmaVoiceEngine.LOCAL_TAMIL_PIPER_TTS -> localVoiceGateway
            requestOptions.avatarEngine == AmmaAvatarEngine.VERTEX_LIVE_VIDEO -> vertexGateway
            else -> firebaseGateway
        }
        activeGateway = chosen
        chosen.connect(language, voice, petName, requestOptions)
    }

    override suspend fun sendAudioChunk(pcm16kBytes: ByteArray) {
        activeGateway.sendAudioChunk(pcm16kBytes)
    }

    override suspend fun sendUserText(text: String) {
        activeGateway.sendUserText(text)
    }

    override suspend fun triggerOpeningGreeting(language: AmmaLanguage, petName: String) {
        activeGateway.triggerOpeningGreeting(language, petName)
    }

    override suspend fun setMicMuted(muted: Boolean) {
        activeGateway.setMicMuted(muted)
    }

    override suspend fun disconnect() {
        firebaseGateway.disconnect()
        localVoiceGateway.disconnect()
        vertexGateway.disconnect()
    }
}

/**
 * Firebase AI Logic implementation of the Gemini Live API using
 * `Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel("gemini-3.1-flash-live-preview")`
 * and `LiveSession.startAudioConversation(...)`.
 *
 * Secured transparently via Firebase App Check — no hardcoded or client-side API key needed.
 */
@OptIn(PublicPreviewAPI::class)
class FirebaseGeminiLiveGateway : LiveConversationGateway {

    companion object {
        const val LIVE_MODEL_NAME = "gemini-3.1-flash-live-preview"
        private const val INPUT_PCM_MIME = "audio/pcm;rate=16000"
    }

    private val _events = MutableSharedFlow<LiveSessionEvent>(extraBufferCapacity = 128)
    override val events: Flow<LiveSessionEvent> = _events.asSharedFlow()

    override val managesNativeAudio: Boolean = true

    private var liveSession: LiveSession? = null

    override suspend fun connect(
        language: AmmaLanguage,
        voice: AmmaVoice,
        petName: String,
        requestOptions: LiveConnectOptions
    ) {
        disconnect()

        val systemInstructionText = AmmaPersonaPrompt.buildSystemInstruction(language, petName)

        val liveModel = Firebase.ai(
            backend = GenerativeBackend.googleAI()
        ).liveModel(
            modelName = LIVE_MODEL_NAME,
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = Voice(voice.voiceName))
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
                temperature = 0.85f
            },
            systemInstruction = content {
                text(systemInstructionText)
            }
        )

        val session = try {
            withTimeout(30_000L) {
                liveModel.connect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to connect to Gemini Live API", e)
            throw e
        }

        liveSession = session

        try {
            startManagedAudioConversation(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start Gemini Live audio conversation", e)
            disconnect()
            throw e
        }

        _events.tryEmit(LiveSessionEvent.Connected)
    }

    @SuppressLint("MissingPermission")
    private suspend fun startManagedAudioConversation(session: LiveSession) {
        if (session.isClosed() || session.isAudioConversationActive()) return
        val config = liveAudioConversationConfig {
            enableInterruptions = true
            initializationHandler = { audioRecordBuilder, audioTrackBuilder ->
                runCatching {
                    audioRecordBuilder.setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                }
                runCatching {
                    audioTrackBuilder.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                }
            }
            transcriptHandler = { inputTranscription, outputTranscription ->
                inputTranscription?.text?.takeIf { it.isNotEmpty() }?.let { delta ->
                    _events.tryEmit(LiveSessionEvent.InputTranscriptDelta(delta))
                }
                outputTranscription?.text?.takeIf { it.isNotEmpty() }?.let { delta ->
                    _events.tryEmit(LiveSessionEvent.OutputTranscriptDelta(delta))
                }
            }
            goAwayHandler = { _ ->
                Log.w(TAG, "Gemini Live server requested graceful reconnect (GoAway)")
                _events.tryEmit(
                    LiveSessionEvent.Error(
                        "Session reached server time limit. Tap Start Conversation to continue."
                    )
                )
            }
        }
        session.startAudioConversation(config)
    }

    override suspend fun setMicMuted(muted: Boolean) {
        val session = liveSession ?: return
        if (session.isClosed()) return
        runCatching {
            if (muted) {
                if (session.isAudioConversationActive()) {
                    session.stopAudioConversation()
                }
            } else {
                startManagedAudioConversation(session)
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed to toggle LiveSession audio conversation mute=$muted", err)
        }
    }

    override suspend fun sendAudioChunk(pcm16kBytes: ByteArray) {
        val session = liveSession ?: return
        if (session.isClosed() || session.isAudioConversationActive() || pcm16kBytes.isEmpty()) return
        try {
            session.sendAudioRealtime(InlineData(pcm16kBytes, INPUT_PCM_MIME))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Dropped realtime audio chunk: ${e.localizedMessage}")
        }
    }

    override suspend fun sendUserText(text: String) {
        val session = liveSession ?: return
        if (session.isClosed() || text.isBlank()) return
        session.send(text.trim(), turnComplete = true)
    }

    override suspend fun triggerOpeningGreeting(language: AmmaLanguage, petName: String) {
        val session = liveSession ?: return
        if (session.isClosed()) return
        val greetingPrompt = AmmaPersonaPrompt.buildOpeningGreetingPrompt(language, petName)
        session.send(greetingPrompt, turnComplete = true)
    }

    override suspend fun disconnect() {
        val session = liveSession
        liveSession = null
        if (session != null) {
            runCatching {
                if (session.isAudioConversationActive()) {
                    session.stopAudioConversation()
                }
                session.stopReceiving()
                session.close()
            }.onFailure {
                Log.w(TAG, "Error closing LiveSession", it)
            }
        }
    }
}
