package com.example.live

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.data.AmmaLanguage
import com.example.data.AmmaVoice
import com.example.data.VertexAvatarSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val TAG = "VertexLiveVideoGateway"

/**
 * Runtime configuration for Vertex AI Gemini 3.8 Live (`LlmBidiService/BidiGenerateContent`).
 * Values come from BuildConfig (populated via AI Studio Secrets / `.env`).
 */
data class VertexLiveConfig(
    val projectId: String = BuildConfig.VERTEX_PROJECT_ID,
    val location: String = BuildConfig.VERTEX_LOCATION,
    val accessToken: String = BuildConfig.VERTEX_ACCESS_TOKEN,
    val modelId: String = DEFAULT_MODEL_ID
) {
    companion object {
        const val DEFAULT_MODEL_ID = "gemini-3.8-live"
        private const val PLACEHOLDER_PROJECT = "YOUR_GCP_PROJECT_ID"
        private const val PLACEHOLDER_TOKEN = "YOUR_VERTEX_ACCESS_TOKEN"
    }

    private val trimmedToken: String get() = accessToken.trim()
    private val hasValidToken: Boolean
        get() = trimmedToken.isNotBlank() && trimmedToken != PLACEHOLDER_TOKEN

    private val hasProjectId: Boolean
        get() = projectId.isNotBlank() && projectId != PLACEHOLDER_PROJECT

    /**
     * Vertex AI Express / Google Cloud API keys begin with "AQ." or "AIza" and authenticate via
     * `x-goog-api-key` / `?key=`, whereas OAuth2 tokens (`ya29.*`) authenticate via `Authorization: Bearer`.
     */
    val isApiKeyCredential: Boolean
        get() = trimmedToken.startsWith("AQ.") || trimmedToken.startsWith("AIza")

    private val isDeveloperApiKey: Boolean
        get() = trimmedToken.startsWith("AIza") && !hasProjectId

    val isConfigured: Boolean
        get() = hasValidToken && (isApiKeyCredential || (hasProjectId && location.isNotBlank()))

    fun buildWebSocketUrl(): String {
        val base = when {
            isDeveloperApiKey ->
                "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
            hasProjectId && location.isNotBlank() ->
                "wss://${location.trim()}-aiplatform.googleapis.com/ws/google.cloud.aiplatform.v1.LlmBidiService/BidiGenerateContent"
            else ->
                "wss://aiplatform.googleapis.com/ws/google.cloud.aiplatform.v1.LlmBidiService/BidiGenerateContent"
        }
        return if (isApiKeyCredential && hasValidToken) {
            "$base?key=$trimmedToken"
        } else {
            base
        }
    }

    fun buildModelResourceName(): String {
        return when {
            isDeveloperApiKey -> "models/$modelId"
            hasProjectId && location.isNotBlank() ->
                "projects/${projectId.trim()}/locations/${location.trim()}/publishers/google/models/$modelId"
            else -> "publishers/google/models/$modelId"
        }
    }
}

/**
 * Native Kotlin OkHttp WebSocket client for Vertex AI Gemini 3.8 Live (`gemini-3.8-live`)
 * supporting `response_modalities: ["VIDEO"]` and `avatar_config` (`customized_avatar` using the
 * mother's uploaded photograph PNG or prebuilt `avatar_name`).
 */
class VertexLiveVideoGateway(
    private val configProvider: () -> VertexLiveConfig = { VertexLiveConfig() },
    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
) : LiveConversationGateway {

    private val _events = MutableSharedFlow<LiveSessionEvent>(extraBufferCapacity = 160)
    override val events: Flow<LiveSessionEvent> = _events.asSharedFlow()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var isSetupComplete = false

    override suspend fun connect(
        language: AmmaLanguage,
        voice: AmmaVoice,
        petName: String,
        requestOptions: LiveConnectOptions
    ) {
        disconnect()

        val config = configProvider()
        if (!config.isConfigured) {
            throw IllegalStateException(
                "Vertex AI gemini-3.8-live requires VERTEX_PROJECT_ID, VERTEX_LOCATION, and VERTEX_ACCESS_TOKEN in the AI Studio Secrets panel. You can also switch back to Firebase AI Logic + 60 FPS Mesh in Settings."
            )
        }

        val avatarPngBase64 = if (requestOptions.vertexAvatarSource == VertexAvatarSource.CUSTOM_MOTHER_PHOTO) {
            requestOptions.motherPortraitBitmap?.let { bmp ->
                withContext(Dispatchers.Default) { encodeBitmapToCustomAvatarPng(bmp) }
            }
        } else {
            null
        }

        val setupJson = buildSetupHandshakePayload(
            modelResource = config.buildModelResourceName(),
            language = language,
            voice = voice,
            petName = petName,
            avatarSource = requestOptions.vertexAvatarSource,
            prebuiltAvatarName = requestOptions.prebuiltAvatarName,
            customAvatarPngBase64 = avatarPngBase64
        )

        val setupDeferred = CompletableDeferred<Unit>()
        val requestBuilder = Request.Builder()
            .url(config.buildWebSocketUrl())
        if (config.isApiKeyCredential) {
            requestBuilder.addHeader("x-goog-api-key", config.accessToken.trim())
        } else {
            requestBuilder.addHeader("Authorization", "Bearer ${config.accessToken.trim()}")
        }
        val request = requestBuilder.build()

        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d(TAG, "Vertex AI LlmBidiService WebSocket connected. Sending setup handshake.")
                webSocket.send(setupJson)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerJsonMessage(text, setupDeferred)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                // Vertex AI BidiGenerateContent often sends JSON payloads inside binary frames
                handleServerJsonMessage(bytes.utf8(), setupDeferred)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.w(TAG, "Vertex Live WebSocket closing: code=$code reason=$reason")
                val friendlyMessage = interpretCloseReason(code, reason)
                if (!setupDeferred.isCompleted) {
                    setupDeferred.completeExceptionally(IllegalStateException(friendlyMessage))
                } else if (code != 1000) {
                    _events.tryEmit(LiveSessionEvent.Error(friendlyMessage))
                }
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (this@VertexLiveVideoGateway.webSocket === webSocket) {
                    this@VertexLiveVideoGateway.webSocket = null
                }
                isSetupComplete = false
                if (!setupDeferred.isCompleted) {
                    setupDeferred.completeExceptionally(
                        IllegalStateException(interpretCloseReason(code, reason))
                    )
                } else {
                    _events.tryEmit(LiveSessionEvent.Closed)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "Vertex Live WebSocket failure (HTTP ${response?.code})", t)
                if (this@VertexLiveVideoGateway.webSocket === webSocket) {
                    this@VertexLiveVideoGateway.webSocket = null
                }
                isSetupComplete = false
                val msg = buildString {
                    if (response != null) {
                        append("Vertex AI HTTP ${response.code}: ")
                    }
                    append(t.localizedMessage ?: "Connection to Vertex AI Live Avatar failed.")
                    if (response?.code == 401 || response?.code == 403) {
                        append(" Check that VERTEX_ACCESS_TOKEN is fresh and valid.")
                    }
                }
                if (!setupDeferred.isCompleted) {
                    setupDeferred.completeExceptionally(IllegalStateException(msg, t))
                } else {
                    _events.tryEmit(LiveSessionEvent.Error(msg))
                }
            }
        }

        webSocket = okHttpClient.newWebSocket(request, listener)

        try {
            withTimeout(30_000L) {
                setupDeferred.await()
            }
            _events.tryEmit(LiveSessionEvent.Connected)
        } catch (e: CancellationException) {
            disconnect()
            throw e
        } catch (e: Exception) {
            disconnect()
            throw e
        }
    }

    override suspend fun sendAudioChunk(pcm16kBytes: ByteArray) {
        val ws = webSocket ?: return
        if (!isSetupComplete || pcm16kBytes.isEmpty()) return
        val base64Audio = Base64.encodeToString(pcm16kBytes, Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put(
                "realtime_input",
                JSONObject().apply {
                    put(
                        "media_chunks",
                        JSONArray().put(
                            JSONObject().apply {
                                put("mime_type", "audio/pcm;rate=16000")
                                put("data", base64Audio)
                            }
                        )
                    )
                }
            )
        }
        ws.send(payload.toString())
    }

    override suspend fun sendUserText(text: String) {
        val ws = webSocket ?: return
        if (!isSetupComplete || text.isBlank()) return
        ws.send(buildClientTextTurnPayload(text.trim()))
    }

    override suspend fun triggerOpeningGreeting(language: AmmaLanguage, petName: String) {
        val ws = webSocket ?: return
        if (!isSetupComplete) return
        val greeting = AmmaPersonaPrompt.buildOpeningGreetingPrompt(language, petName)
        ws.send(buildClientTextTurnPayload(greeting))
    }

    override suspend fun disconnect() {
        isSetupComplete = false
        val ws = webSocket
        webSocket = null
        runCatching { ws?.close(1000, "Session ended") }
    }

    internal fun handleServerJsonMessage(
        rawJson: String,
        setupDeferred: CompletableDeferred<Unit>? = null
    ) {
        val parsedEvents = parseServerMessageJson(rawJson)
        for (event in parsedEvents) {
            if (event is LiveSessionEvent.Connected) {
                isSetupComplete = true
                setupDeferred?.complete(Unit)
            } else {
                _events.tryEmit(event)
            }
        }
    }

    companion object {
        /**
         * Builds the exact Vertex AI `BidiGenerateContent` setup JSON handshake for `gemini-3.8-live`.
         */
        fun buildSetupHandshakePayload(
            modelResource: String,
            language: AmmaLanguage,
            voice: AmmaVoice,
            petName: String,
            avatarSource: VertexAvatarSource,
            prebuiltAvatarName: String,
            customAvatarPngBase64: String?
        ): String {
            val generationConfig = JSONObject().apply {
                put("response_modalities", JSONArray().put("VIDEO"))
                put(
                    "speech_config",
                    JSONObject().apply {
                        put(
                            "voice_config",
                            JSONObject().apply {
                                put(
                                    "prebuilt_voice_config",
                                    JSONObject().apply {
                                        put("voice_name", voice.voiceName)
                                    }
                                )
                            }
                        )
                    }
                )
            }

            val avatarConfig = JSONObject().apply {
                if (avatarSource == VertexAvatarSource.CUSTOM_MOTHER_PHOTO && !customAvatarPngBase64.isNullOrBlank()) {
                    put(
                        "customized_avatar",
                        JSONObject().apply {
                            put("image_data", customAvatarPngBase64)
                            put("image_mime_type", "png")
                        }
                    )
                } else {
                    put("avatar_name", prebuiltAvatarName.trim().ifBlank { "THILAGAVATHI" })
                }
            }

            val systemInstruction = JSONObject().apply {
                put(
                    "parts",
                    JSONArray().put(
                        JSONObject().apply {
                            put("text", AmmaPersonaPrompt.buildSystemInstruction(language, petName))
                        }
                    )
                )
            }

            val setup = JSONObject().apply {
                put("model", modelResource)
                put("generation_config", generationConfig)
                put("avatar_config", avatarConfig)
                put("system_instruction", systemInstruction)
                put("input_audio_transcription", JSONObject())
                put("output_audio_transcription", JSONObject())
            }

            return JSONObject().put("setup", setup).toString()
        }

        fun buildClientTextTurnPayload(text: String): String {
            return JSONObject().apply {
                put(
                    "client_content",
                    JSONObject().apply {
                        put(
                            "turns",
                            JSONArray().put(
                                JSONObject().apply {
                                    put("role", "user")
                                    put(
                                        "parts",
                                        JSONArray().put(JSONObject().put("text", text))
                                    )
                                }
                            )
                        )
                        put("turn_complete", true)
                    }
                )
            }.toString()
        }

        /**
         * Parses a single JSON server frame from Vertex AI `BidiGenerateContent` into [LiveSessionEvent]s.
         */
        fun parseServerMessageJson(rawJson: String): List<LiveSessionEvent> {
            val events = mutableListOf<LiveSessionEvent>()
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return events

            if (root.has("setupComplete") || root.has("setup_complete")) {
                events.add(LiveSessionEvent.Connected)
            }

            val serverContent = root.optJSONObject("serverContent")
                ?: root.optJSONObject("server_content")
                ?: return events

            if (serverContent.optBoolean("interrupted", false)) {
                events.add(LiveSessionEvent.Interrupted)
            }

            val inputTx = serverContent.optJSONObject("inputTranscription")
                ?: serverContent.optJSONObject("input_transcription")
            inputTx?.optString("text")?.takeIf { it.isNotEmpty() }?.let { delta ->
                events.add(LiveSessionEvent.InputTranscriptDelta(delta))
            }

            val outputTx = serverContent.optJSONObject("outputTranscription")
                ?: serverContent.optJSONObject("output_transcription")
            outputTx?.optString("text")?.takeIf { it.isNotEmpty() }?.let { delta ->
                events.add(LiveSessionEvent.OutputTranscriptDelta(delta))
            }

            val modelTurn = serverContent.optJSONObject("modelTurn")
                ?: serverContent.optJSONObject("model_turn")
            val parts = modelTurn?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val partText = part.optString("text", "")
                    if (partText.isNotEmpty()) {
                        events.add(LiveSessionEvent.OutputTranscriptDelta(partText))
                    }
                    val inlineData = part.optJSONObject("inlineData")
                        ?: part.optJSONObject("inline_data")
                    if (inlineData != null) {
                        val mimeType = inlineData.optString("mimeType")
                            .ifEmpty { inlineData.optString("mime_type") }
                        val b64 = inlineData.optString("data", "")
                        if (mimeType.isNotEmpty() && b64.isNotEmpty()) {
                            val decoded = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
                            if (decoded != null && decoded.isNotEmpty()) {
                                when {
                                    mimeType.startsWith("video/") -> {
                                        events.add(LiveSessionEvent.VideoChunk(decoded, mimeType))
                                    }
                                    mimeType.startsWith("image/") -> {
                                        val bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.size)
                                        if (bmp != null) {
                                            events.add(LiveSessionEvent.VideoFrame(bmp))
                                        }
                                    }
                                    mimeType.startsWith("audio/") -> {
                                        events.add(LiveSessionEvent.AudioChunk(decoded))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (serverContent.optBoolean("turnComplete", false) ||
                serverContent.optBoolean("turn_complete", false)
            ) {
                events.add(LiveSessionEvent.TurnComplete)
            }

            return events
        }

        private fun interpretCloseReason(code: Int, reason: String): String {
            return when {
                code == 1007 && reason.contains("allowlist", ignoreCase = true) ->
                    "Your GCP project is not allowlisted for Vertex customized_avatar yet (code 1007). Switch to Prebuilt Avatar or Firebase AI Logic + 60 FPS Mesh in Settings."
                code == 1007 ->
                    "Vertex AI setup rejected (code 1007): ${reason.ifBlank { "Invalid configuration or avatar feature not enabled on project." }}"
                reason.isNotBlank() ->
                    "Vertex AI Live disconnected ($code): $reason"
                else ->
                    "Vertex AI Live session closed (code $code)."
            }
        }

        const val CUSTOM_AVATAR_MIN_WIDTH = 704
        const val CUSTOM_AVATAR_MIN_HEIGHT = 1280
        private const val CUSTOM_AVATAR_MAX_LONG_SIDE = 1670

        /**
         * Ensures the bitmap meets Gemini 3.8 Live `customized_avatar` resolution constraints
         * (minimum 704x1280 PNG), preserving original dimensions when already in range.
         */
        fun normalizeForCustomAvatar(bitmap: Bitmap): Bitmap {
            var targetW = bitmap.width
            var targetH = bitmap.height

            if (targetW < CUSTOM_AVATAR_MIN_WIDTH || targetH < CUSTOM_AVATAR_MIN_HEIGHT) {
                val scaleUp = maxOf(
                    CUSTOM_AVATAR_MIN_WIDTH.toFloat() / targetW.coerceAtLeast(1),
                    CUSTOM_AVATAR_MIN_HEIGHT.toFloat() / targetH.coerceAtLeast(1)
                )
                targetW = ceil(targetW * scaleUp).toInt().coerceAtLeast(CUSTOM_AVATAR_MIN_WIDTH)
                targetH = ceil(targetH * scaleUp).toInt().coerceAtLeast(CUSTOM_AVATAR_MIN_HEIGHT)
            } else if (maxOf(targetW, targetH) > CUSTOM_AVATAR_MAX_LONG_SIDE) {
                val scaleDown = CUSTOM_AVATAR_MAX_LONG_SIDE.toFloat() / maxOf(targetW, targetH)
                val scaledW = (targetW * scaleDown).roundToInt()
                val scaledH = (targetH * scaleDown).roundToInt()
                if (scaledW >= CUSTOM_AVATAR_MIN_WIDTH && scaledH >= CUSTOM_AVATAR_MIN_HEIGHT) {
                    targetW = scaledW
                    targetH = scaledH
                }
            }

            return if (targetW == bitmap.width && targetH == bitmap.height) {
                bitmap
            } else {
                Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
            }
        }

        private fun encodeBitmapToCustomAvatarPng(bitmap: Bitmap): String {
            val target = normalizeForCustomAvatar(bitmap)
            val stream = ByteArrayOutputStream()
            target.compress(Bitmap.CompressFormat.PNG, 100, stream)
            if (target !== bitmap) target.recycle()
            return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        }
    }
}
