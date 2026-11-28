Place your 3D mother avatar file here as:
  app/src/main/assets/amma.glb

Recommended GLB specifications for Amma AI (SceneView + Google Filament):
- Format: Binary glTF 2.0 (.glb) with embedded PBR textures.
- Orientation: Facing +Z, Y-up (standard glTF).
- Facial blendshapes (optional, automatically detected if present):
  - Blinking: eyeBlinkLeft, eyeBlinkRight (or blink_l / blink_r)
  - Smiling: mouthSmileLeft, mouthSmileRight, cheekSquintLeft, cheekSquintRight
  - Jaw & Speech: jawOpen, mouthOpen, mouthFunnel, mouthPucker, mouthClose
  - Visemes: viseme_aa, viseme_E, viseme_I, viseme_O, viseme_U, viseme_PP, viseme_FF, viseme_TH, viseme_SS, viseme_sil
  - Brows: browInnerUp, browOuterUpLeft, browOuterUpRight
- Skeletal rig (optional, automatically detected for head/neck/jaw/spine breathing & speech fallback):
  - Head, Neck, Jaw, Spine2 / UpperChest / Chest

You can also import amma.glb at runtime directly from the app without rebuilding.
