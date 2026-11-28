package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

private const val TAG = "LiveVideoAvatarPlayer"

/**
 * Renders live 24 FPS streaming avatar video received from Vertex AI `gemini-3.8-live`
 * (`response_modalities: ["VIDEO"]`), supporting both queued MP4 video chunks (via native
 * TextureView + MediaPlayer) and individual decoded JPEG/PNG video frames, with instant
 * flush on barge-in interruption.
 */
@Composable
fun LiveVideoAvatarPlayer(
    videoChunkFlow: Flow<ByteArray>,
    latestVideoFrame: Bitmap?,
    flushSignal: Int,
    onPlaybackStateChanged: (isPlayingVideo: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val segmentQueue = remember { ConcurrentLinkedQueue<File>() }
    val isPlayingSegment = remember { AtomicBoolean(false) }
    val fileSeq = remember { AtomicInteger(0) }
    var activeSurface by remember { mutableStateOf<Surface?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var hasActiveVideoStream by remember { mutableStateOf(false) }

    fun releasePlayerAndQueue() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.reset()
            mediaPlayer?.release()
        }
        mediaPlayer = null
        isPlayingSegment.set(false)
        hasActiveVideoStream = false
        onPlaybackStateChanged(false)
        while (true) {
            val file = segmentQueue.poll() ?: break
            runCatching { file.delete() }
        }
    }

    fun playNextSegment(textureView: TextureView?) {
        val surface = activeSurface ?: return
        if (!isPlayingSegment.compareAndSet(false, true)) return
        val nextFile = segmentQueue.poll()
        if (nextFile == null) {
            isPlayingSegment.set(false)
            hasActiveVideoStream = false
            onPlaybackStateChanged(false)
            return
        }

        try {
            val player = mediaPlayer ?: MediaPlayer().also { mp ->
                mp.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                mp.setSurface(surface)
                mediaPlayer = mp
            }
            player.reset()
            player.setSurface(surface)
            player.setDataSource(nextFile.absolutePath)
            player.setOnVideoSizeChangedListener { _, videoW, videoH ->
                textureView?.let { tv ->
                    applyCenterCropTransform(tv, videoW, videoH)
                }
            }
            player.setOnPreparedListener { mp ->
                hasActiveVideoStream = true
                onPlaybackStateChanged(true)
                mp.start()
            }
            player.setOnCompletionListener {
                runCatching { nextFile.delete() }
                isPlayingSegment.set(false)
                playNextSegment(textureView)
            }
            player.setOnErrorListener { _, what, extra ->
                Log.w(TAG, "MediaPlayer segment error what=$what extra=$extra")
                runCatching { nextFile.delete() }
                isPlayingSegment.set(false)
                playNextSegment(textureView)
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play Vertex Live video segment", e)
            runCatching { nextFile.delete() }
            isPlayingSegment.set(false)
            hasActiveVideoStream = false
            onPlaybackStateChanged(false)
        }
    }

    var textureViewRef by remember { mutableStateOf<TextureView?>(null) }

    // Flush queued video immediately on barge-in interruption or end call
    LaunchedEffect(flushSignal) {
        if (flushSignal > 0) {
            releasePlayerAndQueue()
        }
    }

    // Buffer incoming MP4 chunks from Vertex AI into cache files and feed MediaPlayer
    LaunchedEffect(videoChunkFlow) {
        videoChunkFlow.collect { mp4Bytes ->
            val segFile = withContext(Dispatchers.IO) {
                val f = File(context.cacheDir, "vertex_avatar_${fileSeq.incrementAndGet()}.mp4")
                f.writeBytes(mp4Bytes)
                f
            }
            segmentQueue.add(segFile)
            playNextSegment(textureViewRef)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            releasePlayerAndQueue()
            activeSurface?.release()
            activeSurface = null
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("vertex_live_video_player")
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            activeSurface?.release()
                            activeSurface = Surface(st)
                            playNextSegment(this@apply)
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            releasePlayerAndQueue()
                            activeSurface?.release()
                            activeSurface = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                    textureViewRef = this
                }
            }
        )

        // Direct frame fallback when Vertex streams JPEG/PNG video frames instead of MP4 segments
        if (!hasActiveVideoStream && latestVideoFrame != null && !latestVideoFrame.isRecycled) {
            Image(
                bitmap = latestVideoFrame.asImageBitmap(),
                contentDescription = "Live Vertex AI video avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun applyCenterCropTransform(textureView: TextureView, videoW: Int, videoH: Int) {
    val viewW = textureView.width.toFloat()
    val viewH = textureView.height.toFloat()
    if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return

    val videoRatio = videoW.toFloat() / videoH.toFloat()
    val viewRatio = viewW / viewH

    var scaleX = 1f
    var scaleY = 1f
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
    } else {
        scaleY = viewRatio / videoRatio
    }

    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewW * 0.5f, viewH * 0.5f)
    }
    textureView.setTransform(matrix)
}
