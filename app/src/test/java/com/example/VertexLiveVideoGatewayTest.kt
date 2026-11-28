package com.example

import android.graphics.Bitmap
import com.example.data.AmmaLanguage
import com.example.data.AmmaVoice
import com.example.data.VertexAvatarSource
import com.example.live.LiveSessionEvent
import com.example.live.VertexLiveConfig
import com.example.live.VertexLiveVideoGateway
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VertexLiveVideoGatewayTest {

    @Test
    fun `VertexLiveConfig constructs exact LlmBidiService WSS URI and gemini-3-8-live model resource`() {
        val cfg = VertexLiveConfig(
            projectId = "my-gcp-proj",
            location = "us-central1",
            accessToken = "ya29.sample-token"
        )
        assertTrue(cfg.isConfigured)
        assertEquals(
            "wss://us-central1-aiplatform.googleapis.com/ws/google.cloud.aiplatform.v1.LlmBidiService/BidiGenerateContent",
            cfg.buildWebSocketUrl()
        )
        assertEquals(
            "projects/my-gcp-proj/locations/us-central1/publishers/google/models/gemini-3.8-live",
            cfg.buildModelResourceName()
        )
    }

    @Test
    fun `placeholder VertexLiveConfig reports isConfigured false`() {
        val unconfigured = VertexLiveConfig(
            projectId = "YOUR_GCP_PROJECT_ID",
            location = "us-central1",
            accessToken = "YOUR_VERTEX_ACCESS_TOKEN"
        )
        assertFalse(unconfigured.isConfigured)
    }

    @Test
    fun `VertexLiveConfig detects Vertex Express AQ api key and formats key query param`() {
        val expressCfg = VertexLiveConfig(
            projectId = "YOUR_GCP_PROJECT_ID",
            location = "us-central1",
            accessToken = "AQ.test-key-placeholder"
        )
        assertTrue(expressCfg.isConfigured)
        assertTrue(expressCfg.isApiKeyCredential)
        assertEquals(
            "wss://aiplatform.googleapis.com/ws/google.cloud.aiplatform.v1.LlmBidiService/BidiGenerateContent?key=AQ.test-key-placeholder",
            expressCfg.buildWebSocketUrl()
        )
        assertEquals("publishers/google/models/gemini-3.8-live", expressCfg.buildModelResourceName())
    }

    @Test
    fun `setup handshake JSON includes VIDEO modality, speech_config, and customized_avatar mother PNG`() {
        val raw = VertexLiveVideoGateway.buildSetupHandshakePayload(
            modelResource = "projects/p/locations/us-central1/publishers/google/models/gemini-3.8-live",
            language = AmmaLanguage.TAMIL,
            voice = AmmaVoice.KORE,
            petName = "கண்ணா",
            avatarSource = VertexAvatarSource.CUSTOM_MOTHER_PHOTO,
            prebuiltAvatarName = "Ben",
            customAvatarPngBase64 = "iVBORw0KGgoAAAANSUhEUg=="
        )
        val setup = JSONObject(raw).getJSONObject("setup")
        assertEquals(
            "projects/p/locations/us-central1/publishers/google/models/gemini-3.8-live",
            setup.getString("model")
        )
        val genCfg = setup.getJSONObject("generation_config")
        assertEquals("VIDEO", genCfg.getJSONArray("response_modalities").getString(0))
        assertEquals(
            "Kore",
            genCfg.getJSONObject("speech_config")
                .getJSONObject("voice_config")
                .getJSONObject("prebuilt_voice_config")
                .getString("voice_name")
        )
        val customAvatar = setup.getJSONObject("avatar_config").getJSONObject("customized_avatar")
        assertEquals("png", customAvatar.getString("image_mime_type"))
        assertEquals("iVBORw0KGgoAAAANSUhEUg==", customAvatar.getString("image_data"))
        assertTrue(setup.has("input_audio_transcription"))
        assertTrue(setup.has("output_audio_transcription"))
    }

    @Test
    fun `normalizeForCustomAvatar enforces 704x1280 minimum while preserving 942x1670 portrait`() {
        val small = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        val upscaled = VertexLiveVideoGateway.normalizeForCustomAvatar(small)
        assertTrue("Width must be >= 704", upscaled.width >= 704)
        assertTrue("Height must be >= 1280", upscaled.height >= 1280)

        val motherPortrait = Bitmap.createBitmap(942, 1670, Bitmap.Config.ARGB_8888)
        val kept = VertexLiveVideoGateway.normalizeForCustomAvatar(motherPortrait)
        assertEquals(942, kept.width)
        assertEquals(1670, kept.height)
    }

    @Test
    fun `setup handshake JSON uses THILAGAVATHI avatar_name and Puck voice with Amma system_instruction`() {
        val raw = VertexLiveVideoGateway.buildSetupHandshakePayload(
            modelResource = "models/gemini-3.8-live",
            language = AmmaLanguage.BILINGUAL,
            voice = AmmaVoice.PUCK,
            petName = "தங்கம்",
            avatarSource = VertexAvatarSource.PREBUILT_AVATAR,
            prebuiltAvatarName = "THILAGAVATHI",
            customAvatarPngBase64 = null
        )
        val setup = JSONObject(raw).getJSONObject("setup")
        val avatarCfg = setup.getJSONObject("avatar_config")
        assertEquals("THILAGAVATHI", avatarCfg.getString("avatar_name"))
        assertFalse(avatarCfg.has("customized_avatar"))
        assertEquals(
            "Puck",
            setup.getJSONObject("generation_config")
                .getJSONObject("speech_config")
                .getJSONObject("voice_config")
                .getJSONObject("prebuilt_voice_config")
                .getString("voice_name")
        )
        val systemText = setup.getJSONObject("system_instruction")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertTrue(systemText.contains("Amma AI"))
    }

    @Test
    fun `VertexLiveConfig routes AIza api key without project to Gemini Developer API BidiGenerateContent`() {
        val devApiCfg = VertexLiveConfig(
            projectId = "",
            location = "us-central1",
            accessToken = "AIzaTestSampleKey12345"
        )
        assertTrue(devApiCfg.isConfigured)
        assertEquals(
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=AIzaTestSampleKey12345",
            devApiCfg.buildWebSocketUrl()
        )
        assertEquals("models/gemini-3.8-live", devApiCfg.buildModelResourceName())
    }

    @Test
    fun `parseServerMessageJson decodes setupComplete, video mp4 chunks, Tamil transcripts, and interruptions`() {
        val setupEvents = VertexLiveVideoGateway.parseServerMessageJson("""{"setupComplete":{}}""")
        assertTrue(setupEvents.contains(LiveSessionEvent.Connected))

        val videoPayload = """
            {
              "serverContent": {
                "interrupted": false,
                "outputTranscription": { "text": "வணக்கம் கண்ணா!" },
                "modelTurn": {
                  "parts": [
                    {
                      "inlineData": {
                        "mimeType": "video/mp4",
                        "data": "AAAAIGZ0eXBpc29t"
                      }
                    }
                  ]
                },
                "turnComplete": true
              }
            }
        """.trimIndent()

        val events = VertexLiveVideoGateway.parseServerMessageJson(videoPayload)
        assertTrue(events.any { it is LiveSessionEvent.OutputTranscriptDelta && it.text == "வணக்கம் கண்ணா!" })
        assertTrue(events.any { it is LiveSessionEvent.VideoChunk && it.mimeType == "video/mp4" && it.bytes.isNotEmpty() })
        assertTrue(events.any { it is LiveSessionEvent.TurnComplete })

        val interruptEvents = VertexLiveVideoGateway.parseServerMessageJson(
            """{"serverContent":{"interrupted":true}}"""
        )
        assertTrue(interruptEvents.contains(LiveSessionEvent.Interrupted))
    }
}
