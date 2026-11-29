AMMA AI V5.1 — CUSTOM RIGGED 3D MOTHER AVATAR DROP-IN DIRECTORY
===============================================================

Place your final custom-sculpted, rigged binary glTF 2.0 (.glb) mother character here:

  app/src/main/assets/avatars/amma.glb

IMPORTANT IDENTITY POLICY
-------------------------
No random or fabricated 3D face is bundled here. Until your real rigged `amma.glb`
(created from your mother's approved reference photograph) is placed at the path above
or imported via the in-app "Import amma.glb" button, Amma AI displays the temporary
3D Studio placeholder.

Once `amma.glb` is dropped into this folder and the app is rebuilt (or imported at runtime),
`GlbAssetLocator` automatically loads it into `AvatarRenderer` (SceneView + Google Filament)
and binds all facial blendshapes, skeletal joints, and Gemini Live conversation audio lip-sync.

SUPPORTED RIG & BLENDSHAPE SPECIFICATION
----------------------------------------
Format:      Binary glTF 2.0 (.glb) with embedded PBR textures, facing +Z, Y-up
Skeletal:    Head, Neck, Jaw, Spine2 / UpperChest / Chest (automatic idle breathing & head motion)
Blinking:    eyeBlinkLeft, eyeBlinkRight (or blink_l, blink_r)
Smiling:     mouthSmileLeft, mouthSmileRight, cheekSquintLeft, cheekSquintRight
Eyebrows:    browInnerUp, browOuterUpLeft, browOuterUpRight, browDownLeft, browDownRight
Jaw & Lips:  jawOpen, mouthOpen, mouthFunnel, mouthPucker, mouthClose, mouthPressLeft/Right
Visemes:     viseme_aa, viseme_E, viseme_I, viseme_O, viseme_U, viseme_PP, viseme_FF,
             viseme_TH, viseme_SS, viseme_sil (Oculus / ReadyPlayerMe / VRM / ARKit)
