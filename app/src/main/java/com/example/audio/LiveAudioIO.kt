package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Log
import com.example.avatar.AudioEnergyAnalyzer
import com.example.avatar.AudioFrameMetrics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "LiveAudioIO"

/**
 * Abstraction for bidirectional low-latency PCM audio capture and playback.
 */
interface LiveAudioEngine {
    fun startCapture(
        onMicChunk: (pcmBytes: ByteArray, metrics: AudioFrameMetrics) -> Unit,
        onError: (String) -> Unit
    )

    fun startPlayback(
        onPlaybackMetrics: (metrics: AudioFrameMetrics, isActivelyPlaying: Boolean) -> Unit
    )

    fun startPlayback(
        useMediaLoudspeaker: Boolean,
        onPlaybackMetrics: (metrics: AudioFrameMetrics, isActivelyPlaying: Boolean) -> Unit
    ) {
        startPlayback(onPlaybackMetrics)
    }

    fun enqueuePlaybackPcm(pcm24kBytes: ByteArray)
    fun flushPlayback()
    fun setMuted(muted: Boolean)
    fun stopAll()
}

/**
 * Android AudioRecord (16kHz mono PCM with AEC/NS) + AudioTrack (24kHz mono PCM low-latency)
 * implementation synchronized with real-time avatar lip-sync energy callbacks.
 */
class AndroidLiveAudioEngine(
    private val context: Context
) : LiveAudioEngine {

    companion object {
        const val INPUT_SAMPLE_RATE = 16_000
        const val OUTPUT_SAMPLE_RATE = 24_000
        private const val INPUT_FRAME_BYTES = 1280 // 40ms @ 16kHz 16-bit mono
        private const val PLAYBACK_SLICE_BYTES = 1200 // 25ms @ 24kHz 16-bit mono
    }

    private val isMuted = AtomicBoolean(false)
    private val isRunning = AtomicBoolean(false)
    private val flushGeneration = AtomicLong(0L)

    private var audioScope: CoroutineScope? = null
    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var playbackChannel: Channel<Pair<Long, ByteArray>>? = null

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var previousAudioMode: Int? = null
    private var previousSpeakerphoneOn: Boolean? = null
    private var mediaFocusRequest: AudioFocusRequest? = null

    private fun ensureScope(): CoroutineScope {
        val existing = audioScope
        if (existing != null && existing.isActive) return existing
        return CoroutineScope(SupervisorJob() + Dispatchers.IO).also { audioScope = it }
    }

    @SuppressLint("MissingPermission")
    override fun startCapture(
        onMicChunk: (pcmBytes: ByteArray, metrics: AudioFrameMetrics) -> Unit,
        onError: (String) -> Unit
    ) {
        captureJob?.cancel()
        configureAudioSessionForVoice()
        isRunning.set(true)

        val scope = ensureScope()
        captureJob = scope.launch {
            var localRecord: AudioRecord? = null
            try {
                val minBuf = AudioRecord.getMinBufferSize(
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) {
                    onError("Microphone hardware buffer could not be initialized.")
                    return@launch
                }
                val bufferSize = maxOf(minBuf * 2, INPUT_FRAME_BYTES * 4)

                localRecord = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (localRecord.state != AudioRecord.STATE_INITIALIZED) {
                    onError("Unable to open Android microphone for live audio capture.")
                    localRecord.release()
                    return@launch
                }

                audioRecord = localRecord
                attachAudioEffects(localRecord.audioSessionId)
                localRecord.startRecording()

                val readBuffer = ByteArray(INPUT_FRAME_BYTES)
                while (isActive && isRunning.get()) {
                    val bytesRead = localRecord.read(readBuffer, 0, readBuffer.size)
                    if (bytesRead > 0) {
                        if (isMuted.get()) {
                            onMicChunk(ByteArray(0), AudioFrameMetrics())
                        } else {
                            val chunkCopy = readBuffer.copyOf(bytesRead)
                            val metrics = AudioEnergyAnalyzer.analyzePcm16(
                                pcmBytes = chunkCopy,
                                length = bytesRead,
                                gainMultiplier = 1.35f
                            )
                            onMicChunk(chunkCopy, metrics)
                        }
                    } else if (bytesRead < 0) {
                        Log.w(TAG, "AudioRecord read returned error code: $bytesRead")
                        delay(20)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                Log.e(TAG, "Microphone permission missing during capture", e)
                onError("Microphone permission is required to talk with Amma.")
            } catch (e: Exception) {
                Log.e(TAG, "Audio capture error", e)
                onError(e.localizedMessage ?: "Microphone capture encountered an error.")
            } finally {
                releaseCaptureResources(localRecord)
            }
        }
    }

    override fun startPlayback(
        onPlaybackMetrics: (metrics: AudioFrameMetrics, isActivelyPlaying: Boolean) -> Unit
    ) {
        startPlayback(useMediaLoudspeaker = false, onPlaybackMetrics = onPlaybackMetrics)
    }

    override fun startPlayback(
        useMediaLoudspeaker: Boolean,
        onPlaybackMetrics: (metrics: AudioFrameMetrics, isActivelyPlaying: Boolean) -> Unit
    ) {
        playbackJob?.cancel()
        playbackChannel?.close()

        if (useMediaLoudspeaker) {
            requestMediaLoudspeakerFocus()
        } else {
            configureAudioSessionForVoice()
        }

        val channel = Channel<Pair<Long, ByteArray>>(Channel.UNLIMITED)
        playbackChannel = channel
        val scope = ensureScope()

        playbackJob = scope.launch {
            var localTrack: AudioTrack? = null
            var loudnessEnhancer: LoudnessEnhancer? = null
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    OUTPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferSize = maxOf(minBuf * 2, PLAYBACK_SLICE_BYTES * 6)

                val format = AudioFormat.Builder()
                    .setSampleRate(OUTPUT_SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val attributes = AudioAttributes.Builder()
                    .setUsage(
                        if (useMediaLoudspeaker) {
                            AudioAttributes.USAGE_MEDIA
                        } else {
                            AudioAttributes.USAGE_VOICE_COMMUNICATION
                        }
                    )
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()

                localTrack = AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                localTrack.setVolume(AudioTrack.getMaxVolume())
                loudnessEnhancer = runCatching {
                    LoudnessEnhancer(localTrack.audioSessionId).apply {
                        setTargetGain(if (useMediaLoudspeaker) 650 else 450)
                        enabled = true
                    }
                }.getOrNull()
                audioTrack = localTrack
                localTrack.play()

                for ((gen, pcmBytes) in channel) {
                    if (!isActive) break
                    if (gen != flushGeneration.get()) continue

                    var offset = 0
                    while (offset < pcmBytes.size && isActive && gen == flushGeneration.get()) {
                        val sliceLen = minOf(PLAYBACK_SLICE_BYTES, pcmBytes.size - offset)
                        val slice = pcmBytes.copyOfRange(offset, offset + sliceLen)
                        val metrics = AudioEnergyAnalyzer.analyzePcm16(
                            pcmBytes = slice,
                            length = sliceLen,
                            gainMultiplier = 1.15f
                        )
                        onPlaybackMetrics(metrics, true)
                        localTrack.write(slice, 0, sliceLen, AudioTrack.WRITE_BLOCKING)
                        offset += sliceLen
                    }

                    if (channel.isEmpty) {
                        if (useMediaLoudspeaker) {
                            // Allow hardware AudioTrack ring buffer to finish playing the final syllable
                            delay(260L)
                        }
                        onPlaybackMetrics(AudioFrameMetrics(), false)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AudioTrack playback error", e)
            } finally {
                onPlaybackMetrics(AudioFrameMetrics(), false)
                runCatching { loudnessEnhancer?.release() }
                runCatching {
                    localTrack?.pause()
                    localTrack?.flush()
                    localTrack?.stop()
                    localTrack?.release()
                }
                if (audioTrack === localTrack) audioTrack = null
                if (useMediaLoudspeaker) {
                    abandonMediaLoudspeakerFocus()
                }
            }
        }
    }

    override fun enqueuePlaybackPcm(pcm24kBytes: ByteArray) {
        if (pcm24kBytes.isEmpty()) return
        playbackChannel?.trySend(flushGeneration.get() to pcm24kBytes)
    }

    override fun flushPlayback() {
        flushGeneration.incrementAndGet()
        val ch = playbackChannel
        if (ch != null) {
            while (ch.tryReceive().isSuccess) {
                // Drain buffered audio immediately for crisp barge-in interruption
            }
        }
        runCatching {
            audioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                    track.play()
                }
            }
        }
    }

    override fun setMuted(muted: Boolean) {
        isMuted.set(muted)
    }

    override fun stopAll() {
        isRunning.set(false)
        flushGeneration.incrementAndGet()
        captureJob?.cancel()
        playbackJob?.cancel()
        playbackChannel?.close()
        playbackChannel = null
        audioScope?.cancel()
        audioScope = null
        restoreAudioSession()
    }

    private fun attachAudioEffects(sessionId: Int) {
        runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }
        }.onFailure {
            Log.w(TAG, "Optional AEC/NS audio effects could not be attached", it)
        }
    }

    private fun releaseCaptureResources(localRecord: AudioRecord?) {
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching {
            localRecord?.stop()
            localRecord?.release()
        }
        if (audioRecord === localRecord) audioRecord = null
    }

    private fun requestMediaLoudspeakerFocus() {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (am.mode != AudioManager.MODE_NORMAL) {
                am.mode = AudioManager.MODE_NORMAL
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { am.clearCommunicationDevice() }
            }
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .build()
            mediaFocusRequest = req
            am.requestAudioFocus(req)
        }.onFailure {
            Log.w(TAG, "Could not request media audio focus", it)
        }
    }

    private fun abandonMediaLoudspeakerFocus() {
        val req = mediaFocusRequest ?: return
        mediaFocusRequest = null
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            am.abandonAudioFocusRequest(req)
        }
    }

    @Suppress("DEPRECATION")
    private fun configureAudioSessionForVoice() {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (previousAudioMode == null) {
                previousAudioMode = am.mode
                previousSpeakerphoneOn = am.isSpeakerphoneOn
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            // Route warm voice playback to speakerphone so the user can watch Amma's talking avatar
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val hasExternalHeadset = am.availableCommunicationDevices.any { dev ->
                    dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        dev.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
                if (!hasExternalHeadset) {
                    val speaker = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) {
                        am.setCommunicationDevice(speaker)
                    }
                }
            }
            am.isSpeakerphoneOn = true
        }.onFailure {
            Log.w(TAG, "Could not configure AudioManager communication mode", it)
        }
    }

    @Suppress("DEPRECATION")
    private fun restoreAudioSession() {
        abandonMediaLoudspeakerFocus()
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching { am.clearCommunicationDevice() }
            }
            previousAudioMode?.let { am.mode = it }
            previousSpeakerphoneOn?.let { am.isSpeakerphoneOn = it }
            previousAudioMode = null
            previousSpeakerphoneOn = null
        }
    }
}
