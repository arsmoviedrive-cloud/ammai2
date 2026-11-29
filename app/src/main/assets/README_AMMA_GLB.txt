Place your final custom rigged 3D mother avatar file at the primary V5.1 path:
  app/src/main/assets/avatars/amma.glb

(Legacy fallback paths `app/src/main/assets/amma.glb` and `app/src/main/assets/models/amma.glb`
are also checked automatically if `avatars/amma.glb` is not present.)

Recommended GLB specifications for Amma AI (SceneView + Google Filament):
- Format: Binary glTF 2.0 (.glb) with embedded PBR textures.
- Orientation: Facing +Z, Y-up (standard glTF).
- Facial blendshapes (automatically detected if present):
  - Blinking: eyeBlinkLeft, eyeBlinkRight (or blink_l / blink_r)
  - Smiling: mouthSmileLeft, mouthSmileRight, cheekSquintLeft, cheekSquintRight
  - Eyebrows: browInnerUp, browOuterUpLeft, browOuterUpRight, browDownLeft, browDownRight
  - Jaw & Speech: jawOpen, mouthOpen, mouthFunnel, mouthPucker, mouthClose
  - Visemes: viseme_aa, viseme_E, viseme_I, viseme_O, viseme_U, viseme_PP, viseme_FF, viseme_TH, viseme_SS, viseme_sil
- Skeletal rig (automatically detected for head/neck/jaw/spine breathing & speech fallback):
  - Head, Neck, Jaw, Spine2 / UpperChest / Chest

You can also hot-load amma.glb at runtime directly from the app via "Import amma.glb" without rebuilding.
