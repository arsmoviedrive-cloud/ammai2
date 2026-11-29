package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.compose.runtime.Immutable
import com.example.data.AmmaLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private const val TAG = "LocalTamilTtsEngine"

/**
 * Metadata describing the active free on-device Tamil TTS engine (Piper or Android system TTS).
 */
@Immutable
data class LocalVoiceEngineInfo(
    val enginePackage: String = "",
    val engineLabel: String = "Device Tamil TTS",
    val voiceName: String = "ta-IN",
    val isPiperEngine: Boolean = false,
    val isTamilAvailable: Boolean = false
)

/**
 * Pure-Kotlin WAV RIFF header parser and linear resampler that converts synthesized WAV files
 * from Android / Piper TTS into 24 kHz 16-bit mono PCM suitable for `AndroidLiveAudioEngine`
 * and `LipSyncController`.
 */
object WavPcmDecoder {
    const val TARGET_SAMPLE_RATE_HZ = 24_000

    /**
     * Decodes a standard 16-bit PCM RIFF/WAVE byte array into 24 kHz 16-bit mono little-endian PCM.
     * Returns an empty array if the header is invalid or non-PCM.
     */
    fun decodeWavToPcm24kMono(wavBytes: ByteArray): ByteArray {
        if (wavBytes.size < 44) return ByteArray(0)
        // Check "RIFF" and "WAVE"
        if (wavBytes[0] != 'R'.code.toByte() ||
            wavBytes[1] != 'I'.code.toByte() ||
            wavBytes[2] != 'F'.code.toByte() ||
            wavBytes[3] != 'F'.code.toByte() ||
            wavBytes[8] != 'W'.code.toByte() ||
            wavBytes[9] != 'A'.code.toByte() ||
            wavBytes[10] != 'V'.code.toByte() ||
            wavBytes[11] != 'E'.code.toByte()
        ) {
            return ByteArray(0)
        }

        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12
        var audioFormat = 1
        var channels = 1
        var sampleRate = TARGET_SAMPLE_RATE_HZ
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        while (offset + 8 <= wavBytes.size) {
            val chunkId = String(wavBytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4).coerceAtLeast(0)
            val chunkDataStart = offset + 8
            if (chunkId == "fmt " && chunkDataStart + 16 <= wavBytes.size) {
                audioFormat = buf.getShort(chunkDataStart).toInt() and 0xFFFF
                channels = buf.getShort(chunkDataStart + 2).toInt() and 0xFFFF
                sampleRate = buf.getInt(chunkDataStart + 4)
                bitsPerSample = buf.getShort(chunkDataStart + 14).toInt() and 0xFFFF
            } else if (chunkId == "data") {
                dataOffset = chunkDataStart
                dataSize = chunkSize.coerceAtMost((wavBytes.size - chunkDataStart).coerceAtLeast(0))
                break
            }
            val paddedSize = if (chunkSize % 2 == 1) chunkSize + 1 else chunkSize
            offset = chunkDataStart + paddedSize
        }

        if (audioFormat != 1 || bitsPerSample != 16 || channels !in 1..2 || sampleRate <= 0 ||
            dataOffset < 0 || dataSize < 2
        ) {
            return ByteArray(0)
        }

        val frameBytes = channels * 2
        val inputFrames = dataSize / frameBytes
        if (inputFrames == 0) return ByteArray(0)

        // Downmix to mono ShortArray
        val mono = ShortArray(inputFrames)
        for (i in 0 until inputFrames) {
            val bytePos = dataOffset + i * frameBytes
            val left = buf.getShort(bytePos).toInt()
            if (channels == 1) {
                mono[i] = left.toShort()
            } else {
                val right = buf.getShort(bytePos + 2).toInt()
                mono[i] = ((left + right) / 2).toShort()
            }
        }

        if (sampleRate == TARGET_SAMPLE_RATE_HZ) {
            val out = ByteArray(mono.size * 2)
            val outBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
            for (sample in mono) {
                outBuf.putShort(sample)
            }
            return out
        }

        // Linear interpolation resample to 24 kHz mono
        val ratio = sampleRate.toDouble() / TARGET_SAMPLE_RATE_HZ.toDouble()
        val outputSamples = ((inputFrames.toDouble() / ratio).roundToInt()).coerceAtLeast(1)
        val out = ByteArray(outputSamples * 2)
        val outBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until outputSamples) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, inputFrames - 1)
            val idx1 = (idx0 + 1).coerceIn(0, inputFrames - 1)
            val frac = (srcPos - idx0).toFloat()
            val sample = (mono[idx0] * (1f - frac) + mono[idx1] * frac)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            outBuf.putShort(sample)
        }
        return out
    }

    /**
     * RMS-aware speech loudness normalizer with smooth soft-limiting so quiet Android/Piper TTS
     * voices play loudly, warmly, and clearly through the phone's loudspeaker without harsh clipping.
     */
    fun normalizeSpeechVolumePcm16(
        pcmBytes: ByteArray,
        targetRmsFraction: Float = 0.34f,
        maxGain: Float = 4.2f
    ): ByteArray {
        val sampleCount = pcmBytes.size / 2
        if (sampleCount == 0) return pcmBytes

        val inBuf = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        var maxAbs = 0
        var activeSumSq = 0.0
        var activeCount = 0
        for (i in 0 until sampleCount) {
            val s = inBuf.getShort(i * 2).toInt()
            val absS = kotlin.math.abs(s)
            if (absS > maxAbs) maxAbs = absS
            if (absS >= 280) {
                val norm = s / 32768.0
                activeSumSq += norm * norm
                activeCount++
            }
        }
        // Ignore pure silence / digital noise floor
        if (maxAbs < 250 || activeCount == 0) return pcmBytes

        val activeRms = kotlin.math.sqrt(activeSumSq / activeCount.toDouble()).toFloat()
        val rmsGain = if (activeRms > 0.005f) {
            targetRmsFraction.coerceIn(0.18f, 0.48f) / activeRms
        } else {
            1.0f
        }
        val peakSafeGain = (Short.MAX_VALUE * 0.94f) / maxAbs.toFloat()
        val gain = maxOf(peakSafeGain, rmsGain).coerceIn(1.0f, maxGain)
        if (gain <= 1.03f) return pcmBytes

        val out = ByteArray(pcmBytes.size)
        val outBuf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            val norm = (inBuf.getShort(i * 2).toInt() / 32768.0) * gain
            // Smooth soft-knee limiter above +/-0.82 prevents harsh clipping while preserving loudness
            val limited = if (kotlin.math.abs(norm) <= 0.82) {
                norm
            } else {
                val sign = if (norm >= 0.0) 1.0 else -1.0
                val excess = kotlin.math.abs(norm) - 0.82
                sign * (0.82 + 0.16 * kotlin.math.tanh(excess / 0.16))
            }
            val boosted = (limited * Short.MAX_VALUE)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            outBuf.putShort(boosted)
        }
        return out
    }
}

/**
 * ₹0 free local Tamil female speech synthesizer backed by Android's `TextToSpeech` API.
 *
 * - Automatically detects and prefers free open-source **Piper / Sherpa-ONNX Tamil TTS** engines
 *   (e.g., `ta_IN-rasa-medium` Rasa Female) when installed as a system TTS engine on Android.
 * - Falls back cleanly to the device's built-in free Tamil female voice (`ta-IN`).
 * - Synthesizes utterances to 24 kHz mono PCM via `synthesizeToFile` so Amma AI's real-time
 *   `LipSyncController` and `AvatarAnimationController` stay tightly synchronized at ₹0 cost.
 */
class LocalTamilTtsEngine(
    private val context: Context
) {
    companion object {
        private val TAMIL_LOCALE = Locale.forLanguageTag("ta-IN")
        private val ENGLISH_IN_LOCALE = Locale.forLanguageTag("en-IN")
        private val PIPER_ENGINE_KEYWORDS = listOf("piper", "sherpa", "rhasspy", "woheller69")
        private val FEMALE_VOICE_HINTS = listOf("rasa", "female", "ta-in-x-tac", "ta-in-x-tad", "woman", "amma")

        /**
         * Pure helper for selecting the best free Piper-compatible TTS engine package from installed engines.
         */
        fun selectPreferredEnginePackage(enginePackages: List<String>): String? {
            return enginePackages.firstOrNull { pkg ->
                val lower = pkg.lowercase()
                PIPER_ENGINE_KEYWORDS.any { keyword -> lower.contains(keyword) }
            }
        }

        /**
         * Pure helper for scoring Tamil female voice names (preferring Piper Rasa Female & offline ta-IN voices).
         */
        fun scoreTamilVoiceCandidate(
            voiceName: String,
            languageTag: String,
            isNetworkRequired: Boolean
        ): Int {
            val lang = languageTag.lowercase()
            if (!lang.startsWith("ta")) return -1
            var score = 10
            if (lang == "ta-in" || lang == "ta_in") score += 10
            if (!isNetworkRequired) score += 20 // Prefer zero-cost offline local voices
            val lowerName = voiceName.lowercase()
            if (lowerName.contains("rasa")) score += 40 // Piper Tamil Rasa Female
            if (FEMALE_VOICE_HINTS.any { lowerName.contains(it) }) score += 15
            return score
        }
    }

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var initialized = false

    @Volatile
    var engineInfo: LocalVoiceEngineInfo = LocalVoiceEngineInfo()
        private set

    /**
     * Initializes the local Tamil TTS engine (preferring installed Piper TTS if present).
     */
    suspend fun ensureInitialized(): LocalVoiceEngineInfo = withContext(Dispatchers.Main) {
        if (initialized && tts != null) return@withContext engineInfo

        // Step 1: Probe installed engines to detect open-source Piper / Sherpa-ONNX TTS
        val preferredPiperPkg = probeInstalledPiperEngine()
        val ready = CompletableDeferred<Boolean>()

        val listener = TextToSpeech.OnInitListener { status ->
            ready.complete(status == TextToSpeech.SUCCESS)
        }
        val instance = runCatching {
            if (preferredPiperPkg != null) {
                TextToSpeech(context.applicationContext, listener, preferredPiperPkg)
            } else {
                TextToSpeech(context.applicationContext, listener)
            }
        }.getOrNull()

        if (instance == null) {
            Log.w(TAG, "TextToSpeech constructor unavailable on this device")
            engineInfo = LocalVoiceEngineInfo(
                enginePackage = preferredPiperPkg.orEmpty(),
                engineLabel = "Unavailable",
                isPiperEngine = preferredPiperPkg != null,
                isTamilAvailable = false
            )
            return@withContext engineInfo
        }

        val ok = withTimeoutOrNull(8_000L) { ready.await() } == true
        if (!ok) {
            runCatching { instance.shutdown() }
            Log.w(TAG, "Failed to initialize local Tamil TTS engine (piper=$preferredPiperPkg)")
            engineInfo = LocalVoiceEngineInfo(
                enginePackage = preferredPiperPkg.orEmpty(),
                engineLabel = "Unavailable",
                isPiperEngine = preferredPiperPkg != null,
                isTamilAvailable = false
            )
            return@withContext engineInfo
        }

        tts = instance
        initialized = true
        val configured = configureTamilFemaleVoice(instance, preferredPiperPkg)
        engineInfo = configured
        configured
    }

    /**
     * Synthesizes [text] into 24 kHz 16-bit mono PCM bytes so `AndroidLiveAudioEngine` and
     * `LipSyncController` animate Amma's lips directly from the real spoken waveform.
     * Falls back to `tts.speak(...)` if file synthesis is unavailable on the device engine.
     */
    suspend fun synthesizeToPcm24k(text: String, preferEnglish: Boolean = false): ByteArray? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        ensureInitialized()
        val engine = tts ?: return null
        applyLanguagePreference(engine, preferEnglish)

        val tempFile = File(context.cacheDir, "amma_local_tts_${UUID.randomUUID()}.wav")
        val utteranceId = "amma_${UUID.randomUUID()}"
        val done = CompletableDeferred<Boolean>()

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) {
                if (id == utteranceId) done.complete(true)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) done.complete(false)
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) done.complete(false)
            }
        })

        val params = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
        }
        val queued = runCatching {
            engine.synthesizeToFile(trimmed, params, tempFile, utteranceId) == TextToSpeech.SUCCESS
        }.getOrDefault(false)

        if (!queued) {
            tempFile.delete()
            return null
        }

        val completed = withTimeoutOrNull(18_000L) { done.await() } == true
        return withContext(Dispatchers.IO) {
            try {
                if (!completed || !tempFile.exists() || tempFile.length() < 44L) {
                    null
                } else {
                    val wavBytes = tempFile.readBytes()
                    val decoded = WavPcmDecoder.decodeWavToPcm24kMono(wavBytes)
                    if (decoded.isEmpty()) {
                        null
                    } else {
                        WavPcmDecoder.normalizeSpeechVolumePcm16(decoded)
                    }
                }
            } finally {
                tempFile.delete()
            }
        }
    }

    /**
     * Direct speaker fallback if an OEM TTS engine does not support WAV file synthesis.
     */
    suspend fun speakDirectly(text: String, preferEnglish: Boolean = false) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        ensureInitialized()
        val engine = tts ?: return
        applyLanguagePreference(engine, preferEnglish)

        val utteranceId = "amma_direct_${UUID.randomUUID()}"
        val done = CompletableDeferred<Boolean>()
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) {
                if (id == utteranceId) done.complete(true)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) done.complete(false)
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) done.complete(false)
            }
        })
        val speakParams = Bundle().apply {
            putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        val am = runCatching {
            context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        }.getOrNull()
        val focusReq = runCatching {
            if (am != null) {
                if (am.mode != AudioManager.MODE_NORMAL) {
                    am.mode = AudioManager.MODE_NORMAL
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    runCatching { am.clearCommunicationDevice() }
                }
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .build()
                    .also { am.requestAudioFocus(it) }
            } else {
                null
            }
        }.getOrNull()

        try {
            val queued = runCatching {
                engine.speak(trimmed, TextToSpeech.QUEUE_FLUSH, speakParams, utteranceId) == TextToSpeech.SUCCESS
            }.getOrDefault(false)
            if (queued) {
                withTimeoutOrNull(20_000L) { done.await() }
            }
        } finally {
            if (am != null && focusReq != null) {
                runCatching { am.abandonAudioFocusRequest(focusReq) }
            }
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        initialized = false
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    private suspend fun probeInstalledPiperEngine(): String? {
        val probeReady = CompletableDeferred<Boolean>()
        val probe = runCatching {
            TextToSpeech(context.applicationContext) { status ->
                probeReady.complete(status == TextToSpeech.SUCCESS)
            }
        }.getOrNull() ?: return null
        val ok = withTimeoutOrNull(3_500L) { probeReady.await() } == true
        val piperPkg = if (ok) {
            val packages = runCatching { probe.engines.map { it.name } }.getOrDefault(emptyList())
            selectPreferredEnginePackage(packages)
        } else {
            null
        }
        runCatching { probe.shutdown() }
        return piperPkg
    }

    private fun applyLanguagePreference(engine: TextToSpeech, preferEnglish: Boolean) {
        if (!preferEnglish) {
            configureTamilFemaleVoice(engine, engineInfo.enginePackage.takeIf { it.isNotBlank() })
            return
        }
        val enInResult = runCatching { engine.setLanguage(ENGLISH_IN_LOCALE) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (enInResult == TextToSpeech.LANG_MISSING_DATA ||
            enInResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            runCatching { engine.setLanguage(Locale.ENGLISH) }
        }
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            engine.setSpeechRate(0.95f)
            engine.setPitch(1.03f)
        }
    }

    private fun configureTamilFemaleVoice(
        engine: TextToSpeech,
        preferredPiperPkg: String?
    ): LocalVoiceEngineInfo {
        val langResult = runCatching { engine.setLanguage(TAMIL_LOCALE) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        val isTamilSupported = langResult != TextToSpeech.LANG_MISSING_DATA &&
            langResult != TextToSpeech.LANG_NOT_SUPPORTED

        // Choose the best warm offline Tamil female voice (prioritizing Piper Rasa Female)
        val bestVoice = runCatching {
            engine.voices
                ?.filter { it.locale != null }
                ?.maxByOrNull { v ->
                    scoreTamilVoiceCandidate(
                        voiceName = v.name,
                        languageTag = v.locale.toLanguageTag(),
                        isNetworkRequired = v.isNetworkConnectionRequired
                    )
                }
                ?.takeIf {
                    scoreTamilVoiceCandidate(
                        it.name,
                        it.locale.toLanguageTag(),
                        it.isNetworkConnectionRequired
                    ) >= 0
                }
        }.getOrNull()

        if (bestVoice != null) {
            runCatching { engine.voice = bestVoice }
        }
        // Loud, warm media loudspeaker output with natural maternal cadence
        runCatching {
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            engine.setSpeechRate(0.95f)
            engine.setPitch(1.03f)
        }

        val activeEnginePkg = preferredPiperPkg ?: runCatching { engine.defaultEngine }.getOrDefault("")
        val isPiper = selectPreferredEnginePackage(listOf(activeEnginePkg)) != null
        val engineLabel = if (isPiper) {
            "Piper Local Tamil TTS (₹0)"
        } else {
            "Android Local Tamil TTS (₹0)"
        }

        return LocalVoiceEngineInfo(
            enginePackage = activeEnginePkg,
            engineLabel = engineLabel,
            voiceName = bestVoice?.name ?: "ta-IN",
            isPiperEngine = isPiper,
            isTamilAvailable = isTamilSupported || bestVoice != null
        )
    }
}

/**
 * Speaks Amma's loving welcome greeting aloud whenever the app starts, at ₹0 cost.
 */
interface StartupWelcomeSpeaker {
    suspend fun synthesizeWelcomePcm24k(text: String, language: AmmaLanguage): ByteArray?
    suspend fun speakDirectly(text: String, language: AmmaLanguage)
    fun stop()
    fun shutdown()
}

/**
 * Production ₹0 implementation of [StartupWelcomeSpeaker] backed by [LocalTamilTtsEngine].
 */
class LocalTtsStartupWelcomeSpeaker(
    context: Context
) : StartupWelcomeSpeaker {
    private val engine by lazy { LocalTamilTtsEngine(context.applicationContext) }

    override suspend fun synthesizeWelcomePcm24k(text: String, language: AmmaLanguage): ByteArray? {
        return engine.synthesizeToPcm24k(
            text = text,
            preferEnglish = language == AmmaLanguage.ENGLISH
        )
    }

    override suspend fun speakDirectly(text: String, language: AmmaLanguage) {
        engine.speakDirectly(
            text = text,
            preferEnglish = language == AmmaLanguage.ENGLISH
        )
    }

    override fun stop() {
        engine.stopSpeaking()
    }

    override fun shutdown() {
        engine.shutdown()
    }
}
