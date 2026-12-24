# VEAPT: how everything works

VEAPT is a local-only mod menu for **TheNeverEndingWar v1.9** (Quest 2, Unity 6000.6.12f1, IL2CPP, arm64) plus a loader app that installs it on the headset with root. Everything changes your own client. Status: compiled and built, tested step by step on a headset by the owner (menu, finger circles and X-open confirmed working).

## Files
| Path | What it is |
|---|---|
| `dist/VEAPT-Loader.apk` | The loader app (also on the GitHub Releases page). Contains the payload as an asset. |
| `payload/veapt.cpp` | The whole in-game payload: proxy loader, IL2CPP hooks, all mods, menu drawing, input, soundboard, crash catcher. |
| `payload/il2.h` | Small binding layer over the IL2CPP C API. Finds classes, methods and fields **by name at runtime** (no hardcoded offsets). |
| `payload/font_atlas.h`, `payload/logo_data.h` | Generated bitmap font and the 96x96 logo used by the menu (made by `tools/genfont.swift`, `tools/genlogo.swift`). |
| `loader/app/src/main/java/com/veapt/loader/` | Loader source: `MainActivity` (screen), `Injector` (root, backup, patch, sign, install, log), `ApkPatcher` (zip rewrite), `Updater` (self-update). |
| `tools/hoststubs/` | Stubs that let `veapt.cpp` build on a Mac with `-DHOST_PREVIEW` to render the menu to images and run memory checks. |
| `docs/` | These notes, the class-dump findings and the plan. |

## Inject: what the loader does (needs root)
1. Check root (`su -c id` must show uid=0). Root from Singularity is lost on reboot.
2. Back up the original game APK (once, to `/sdcard/VEAPT/original.apk`) and the save data.
3. `ApkPatcher`: copy the original APK, rename `lib/arm64-v8a/libmain.so` to `libmain_orig.so`, add the VEAPT payload as `libmain.so`, drop old signature files, align stored entries. Everything else is copied byte for byte. Patching an already-patched APK replaces the old payload (no duplicate entries).
4. Sign with a key generated on the headset (apksig, v2+v3). Key is kept in the loader's files and backed up to `/sdcard/VEAPT`.
5. Uninstall the game, install the patched copy, restore the save.
Buttons: Check root, Inject, Launch game, Restore original, Sounds, Show log (YES/NO list), Update (self-update from the GitHub latest release), Key ID, and a no-mods diagnostic install.

## Payload: how it gets control
- The game loads `libmain.so` through its NativeLoader. The VEAPT `libmain.so` exports `JNI_OnLoad`, loads the original (`libmain_orig.so`) and forwards to it, then starts a worker thread.
- The worker waits for `libil2cpp.so`, binds the IL2CPP API, resolves Unity and game classes by name (from the v1.9 class dump), and swaps the method pointers of per-frame Unity messages (`WarNet.Update`, `GorillaBodyRig.LateUpdate`, `Gun.Update`) so VEAPT runs once per frame on the main thread.
- Some mods patch the first instructions of a game function (return immediately): god mode (`WarNet.Apply/Die/Bleed`), infinite ammo (`Gun.TakeRound`), camera timer (`Drones.Spend`).
- A crash catcher records whether a crash was inside VEAPT or the game. If the game crashed, the next launch is **safe mode** (all mods off) so one bad mod cannot crash it in a loop.

## The menu
- A quad with a texture the payload draws itself (software rasterizer: rounded rects, gradients, glow, icons, bitmap text, logo). Updated about 12 times a second with an animated border.
- **Wrist mode (default):** the panel follows the left controller, faces you, and is poked with the right fingertip. **World mode:** stays where opened (Settings, Menu mode).
- Finger circle: a ring on the poking fingertip (`GorillaBodyRig.FingerTip`), turns green when pressing.
- Open/close: hold **X + top (index) trigger**. Backup: both grips + both triggers for 0.7 s. X is read three ways (XR devices, legacy input, Input System).
- Tabs: COMBAT, MOVE, PULL, SPAWN, VISUAL, AIM, SOUNDS, CURRENT (everything that is on), SETTINGS. Settings are saved to `veapt_settings.txt`.
- Mods: god mode, infinite ammo, heal, spawn magazine, speed boost, super jump, long arms, noclip, pull (grip by default), platforms, heli and car spawn (moves the existing vehicle to you), ESP markers, camera timer off, aim assist, soundboard (16-bit PCM WAV, plays on your own headset only).

## Where things are on the headset
- Log: `/sdcard/Android/data/com.sef.THEWARRR/files/veapt.log`
- Settings: `.../files/veapt_settings.txt`; sounds: `.../files/sounds/`
- Backups and signing key backup: `/sdcard/VEAPT/`

## Build
NDK r27 (`aarch64-linux-android29-clang++ ... -llog -ldl -laaudio`) builds `libmain.so`; copy it into `loader/app/src/main/assets/`; Gradle 8.10 + AGP 8.7 builds the loader. Loader updates only install over an older loader if signed with the same key (keep `~/.android/debug.keystore`).

## Not included
Kicking or banning, anything that acts on other players, any ban or fair-play bypass. Meant for offline or training use.
