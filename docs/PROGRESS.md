# VEAPT progress (saved 2026-12-23 ~20:15)

## State
- Loader APK built + signed: project/dist/VEAPT-Loader.apk  (sha256 ef3b313fb79e5c2824c73a3414d4ef6a8f865f293a4fc8fbcfd7b1fde70ab581)
- Payload (libmain.so proxy + VEAPT menu) compiled: project/build/libmain.so. NOT tested on a headset.
- Verified on Mac: patcher output on the real v1.9 APK passes unzip/zipalign/apksigner; shipped payload == patched libmain.so; game's original libmain kept as libmain_orig.so.
- GitHub: repo n6z9fcnrpy-cpu/veapt is PRIVATE, release v1.0 exists. Anonymous links return 404 (private) -> the user's link "didn't work". Fix pending a visibility decision.

## What is built
Loader: Check root / Inject (backup to /sdcard/VEAPT, patch, sign with on-device key, reinstall, restore save) / Sounds / Restore original / Launch.
Menu tabs: COMBAT, MOVE, PULL, SPAWN, VISUAL, AIM, SOUNDS, CURRENT, SETTINGS. Open: both grips + both triggers 0.7s. Finger circle on poking fingertip.
Mods: god mode, inf ammo, heal, spawn mag, speed boost, super jump, long arms, noclip, pull (trigger/grip), platforms, heli/car spawn, ESP markers, camera(drone) timer off, aim assist, soundboard (WAV PCM16, local only).

## Key technical facts
- Unity 6000.6.12f1 IL2CPP, metadata v108 (needed Cpp2IL built from source). Class dump: dump_cpp2il/DiffableCs/Assembly-CSharp.
- Game package com.sef.THEWARRR; GameActivity lib "game"; libmain.so = NativeLoader JNI_OnLoad. Payload proxies libmain.so, hooks Unity message methods by swapping MethodInfo.methodPointer (WarNet.Update, GorillaBodyRig.LateUpdate, Gun.Update), patches code with mprotect (WarNet.Apply/Die/Bleed, Gun.TakeRound, Drones.Spend).
- Local rig = GameMenu.Instance.rig; fingertip = GorillaBodyRig.FingerTip(left, out tip).
- Reviewer fixes applied (FindObjectsOfType 2-arg, class-cache, pinning, etc.).

## Not built on purpose
Kicking / anything acting on other players; unbanner / ban or fair-play bypass; anything for public servers.

## Requested, NOT started yet (user said do the link first)
1. Use the user's logo image (purple V with top hat + green VR goggles) as logo (launcher icon, menu, boot screen).
2. Cooler menu + new ideas.
3. Custom loading screen inside the game.
4. Simpler download link.

## If something fails, user says one of
NO ROOT / [n/7] step / ERROR line / NO MENU / [FAIL] stage / CRASH ON START / <mod> DOES NOTHING / CAN'T CONNECT. Log: /sdcard/Android/data/com.sef.THEWARRR/files/veapt.log
- Loader updates install over the old one ONLY if signed with the same key: keep ~/.android/debug.keystore (never commit it).

## Update 20:53 (v1.3)
- User report: finger circles show (payload + hooks + rig OK) but the menu panel was not visible/usable. Fixes: panel now placed from rig.head (not Camera.main, which may be another camera), no-mipmap textures, SETTINGS tab was off the bottom (9 tabs) -> fixed layout.
- In-game menu + boot screen redesigned (logo, animated border, switches, icons). Previewed on the Mac via -DHOST_PREVIEW.
- Loader v1.3: new UI with logo, plain-English Show log (verdict / suspicion / try this, Epic reachability check).
- Menu open = X + top (index) trigger. Pull = grip by default.
- Fixed: second Inject duplicate zip entry.
- Still open: game stuck on "loading into game" (cause unknown; Show log now diagnoses).

## Update 21:00 (v1.4)
- User: game crashed per log, finger circles gone, menu was world-locked but wanted it on the WRIST; saw boot screen but log said menu not drawn (log bug: boot frame not counted).
- Added: wrist-attached menu (left hand) as default, Settings > Menu mode WRIST/WORLD; crash catcher in payload (logs INSIDE VEAPT vs game, pc/lr+module); session-only log parsing; REPORT CODE (VP-S.C.H.T.N.B.F.X.R.) in Show log; finger tip tracked log.
- Decode REPORT CODE: S started, C classes ok, H hook ok, T game scene live, N Epic reachable, B menu/boot frame drawn, F finger tip tracked, X crash (0 none,1 game,2 VEAPT), R game running.

## Update 21:20 (v1.7)
- User: menu opens (X+index/backup both work) but did not follow the left wrist (cause: followWrist gave up when Player.leftHandTransform was null; now uses rig.leftController/leftHandTarget and retries); ESP crashed the game (added alive-checks + crash flag -> SAFE MODE turns all mods off on next launch so a crash cannot loop); Pull also in MOVE tab, Pull hands now from rig controllers.
- Scope decision: the game has its own protection against modified installs. VEAPT is for offline/training use. We do NOT build any workaround for that protection (same line as no unbanner). "Loading into game" on the patched copy may be that protection; the fix is Restore original for online play.
