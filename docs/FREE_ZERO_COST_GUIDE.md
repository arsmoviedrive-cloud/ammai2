# Amma AI V5 — ₹0-Budget Free Development & Installation Guide

This guide documents the **100% ₹0-cost** stack used by Amma AI V5, with zero paid APIs, zero credit-based 3D services, zero embedded API keys, and clear disclosure of every free-tier limitation.

---

## 1. Free Tool Stack (₹0 Budget)

| Component | Free Tool / Technology | Cost & Limitations Disclosure |
| --- | --- | --- |
| Android App & Build | Kotlin, Jetpack Compose, Android Studio / Google AI Studio | ₹0 (Open-source Apache-2.0 Android & Jetpack libraries) |
| AI Conversation | Firebase AI Logic — `gemini-3.1-flash-live-preview` (Live Voice) & `gemini-3.8-flash` (Free-Tier Text + Local TTS) | ₹0 on Google's free tier; **subject to Google's free daily/per-minute quotas**. Paid billing is never auto-enabled. A friendly Tamil + English notice appears if quota is reached. |
| Tamil Female Voice | Free Local Tamil Voice (**Piper TTS** `ta_IN-rasa-medium` Rasa Female or built-in Android `ta-IN` TTS) | ₹0 offline on-device. Piper requires installing a free open-source Android Piper/Sherpa-ONNX TTS engine (instructions below). |
| 3D Character Creation | **Blender** (free & open-source) + **TripoSR** (optional local image-to-3D) | ₹0 software. TripoSR requires a Windows/Mac/Linux PC (ideally 8 GB+ RAM / GPU). Android-only users can use the built-in **2.5D Animated Mother Portrait** immediately at ₹0. |
| 3D Rendering | **Google Filament** + **SceneView** (local on-device) | ₹0 open-source local rendering (`app/src/main/assets/avatars/amma.glb`). |
| Source Code & Updates | **GitHub** (`arsmoviedrive-cloud/ammai2`) | ₹0 public repository & Releases. |

---

## 2. Running Amma AI at ₹0 in Android Studio / Google AI Studio

1. **No API Keys Required**:
   - Amma AI calls Gemini exclusively through **Firebase AI Logic (`Firebase.ai`)** with App Check.
   - Do **NOT** embed any secret API keys in source code or enable paid Cloud billing.
2. **Build & Run**:
   - Open the project in **Android Studio** (or run directly inside Google AI Studio).
   - Sync Gradle and run on an Android 8.0+ (API 26+) device or emulator.
3. **Upload Your Mother's Photograph**:
   - Tap the camera icon in the top bar to pick your mother's photo using Android's zero-permission Photo Picker.
   - The **2.5D Animated Mother Portrait** immediately animates blinking, smiling, head movement, and Tamil lip-sync locally at ₹0 cost.

---

## 3. Installing Free Local Piper Tamil Female Voice (Rasa Female)

Amma AI's **Free Local Tamil Voice (Piper / Device TTS)** mode automatically detects open-source Piper / Sherpa-ONNX TTS engines installed on Android and prefers Tamil female voices (`ta_IN-rasa-medium`).

1. Install a free open-source Piper-compatible Android TTS app (such as **Sherpa-ONNX TTS Engine** or **Piper TTS for Android** from GitHub/F-Droid).
2. Inside the Piper TTS app, download the free Tamil female model:
   - Voice: **`ta_IN-rasa-medium`** (Rasa Female — natural Tamil female voice from PiperHub / Hugging Face Rhasspy Piper voices).
3. Open **Android Settings → System → Languages & input → Text-to-speech output** and verify the Tamil voice is available (or select Piper as preferred engine).
4. Open **Amma AI → Settings → Voice Engine** and select **Free Local Tamil Voice (Piper / Device TTS)**.
   - Amma AI synthesizes the Tamil voice locally to PCM audio and drives real-time jaw & viseme lip-sync automatically!
   - If Piper is not installed yet, Amma AI seamlessly uses your Android phone's built-in free `ta-IN` Tamil TTS voice.

---

## 4. Creating a Custom 3D Mother Avatar (`amma.glb`) for ₹0

### Option A: Android Mobile Only (No Computer)
- Use Amma AI's built-in **2.5D Animated Mother Portrait (₹0 Local)** — it uses your mother's real photograph directly on-device with 60 FPS blinking, warm smiling, breathing, head motion, and synchronized Tamil lip-sync.

### Option B: Windows / Mac / Linux Computer (Free Blender + TripoSR Workflow)
1. **Install Free Blender** (https://www.blender.org) — 100% free & open-source.
2. *(Optional)* **Reconstruct Base Mesh Locally with TripoSR** (https://github.com/VAST-AI-Research/TripoSR):
   - Clone TripoSR locally on a PC with Python 3.10+ (GPU recommended, CPU supported slowly).
   - Run `python run.py mother_photo.png --output-dir output/` to generate a base `.obj`/`.glb` mesh locally at ₹0 (your photo never leaves your computer).
3. **Refine, Rig & Add Facial Blendshapes in Blender**:
   - Import the mesh into Blender, sculpt facial likeness carefully against your mother's reference photo, and add a clean Head/Neck/Jaw/Spine rig.
   - Add ARKit / Oculus facial shape keys (`jawOpen`, `eyeBlinkLeft`, `eyeBlinkRight`, `mouthSmileLeft`, `mouthSmileRight`, `browInnerUp`, `browOuterUpLeft`, `browOuterUpRight`, `browDownLeft`, `browDownRight`, `viseme_aa`, `viseme_E`, `viseme_I`, `viseme_O`, `viseme_U`, `viseme_PP`).
   - Export as **glTF Binary (`.glb`)** with embedded PBR textures, facing **+Z**, **Y-up**.
4. **Drop Into Amma AI**:
   - Copy the file to: `app/src/main/assets/avatars/amma.glb` and rebuild — **or** tap **Import amma.glb** inside the app to hot-load directly from phone storage!
