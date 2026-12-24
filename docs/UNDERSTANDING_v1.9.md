# TheNeverEndingWar v1.9 — what is known (no guesses)

Source: `TheNeverEndingWar_v1.9.apk`, 234,930,968 bytes
SHA-256 `6b1208261e0b15963818b3ea5eccfc28a068bf7426f4835fbe9d57dba45019dd` (downloaded from the itch.io page, free, single upload).

## Facts (read from the files)
- Engine: Unity **6000.6.12f1**, **IL2CPP** (`libil2cpp.so` 64 MB, `global-metadata.dat` 13 MB). arm64-v8a only.
- VR: OpenXR already in (`libUnityOpenXR.so`, `libopenxr_loader.so`, manifest `OPENXR` permissions, `headtracking` required, Oculus VR category, `supportedDevices=quest2|cambria|eureka|quest3s`).
- Package: `com.sef.THEWARRR`. `extractNativeLibs="true"`. Not marked debuggable.
- Signing: APK Signature Scheme **v2 only** (no v1, v3, v4). Signer: CN=Jhousef Rodriguez, O=sef.
  Cert SHA-256 `509c0375c3733575578c80cfec55d13f250455460c05078e772649180f4528e0`.
  => A patched APK cannot keep this signature. Android will not update over it with a different key; the original must be uninstalled first (save data goes with it unless backed up).
- Permissions: INTERNET, ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE, RECORD_AUDIO, MODIFY_AUDIO_SETTINGS, BLUETOOTH, OPENXR, OPENXR_SYSTEM.
- Native libs of note: `libEOSSDK.so` (Epic Online Services), `libgame.so` (152 KB, not examined), `lib_burst_generated.so`.

## Class dump status: FAILED (honest)
- Il2CppInspectorRedux 2026.2 loads `libil2cpp.so` fine but rejects the metadata: **"not of a supported version (108)"**.
- Il2CppDumper v6.7.46 (2024) is older and would not support it either; not installed (no published checksum).
- So: **no struct layouts, no offsets, no method signatures exist yet.** Nothing below is build-dependent data.
- Not yet tried: Cpp2IL (release 2026-02, has checksums), which probably predates this metadata version. Unknown.

## Names found in metadata string table (`dump/metadata_strings_all.txt`)
Game code (Assembly-CSharp) starts at string-table line 61034; saved as `dump/game_code_names_raw.txt`.
These are NAMES ONLY. Which member belongs to which class is not known (grouping is by order, an inference).
- Looks like a Gorilla-Tag-style locomotion game: `GorillaBodyRig`, `StretchArms`, `PalmPoint`, `GripPoint`, `LeftGrip`, `HandTapSounds`.
- Guns / UI: `GunView`, `GunsMenu`, `NextGun`, `PreviousGun`; **`GameMenu`** with `BuildPanel`, `AddButton`, `Paint`, `Respawn`, `SwitchTeam`, `InTraining`, `Haptic`.
- World: `DayNightAtmosphere`, `DoorTeleport`, `FallBarrier`, `MimicBot`, `MonsterStalker`.
- Multiplayer: `PlayerNetwork`, `BroadcastData`, `UseRelay`, `RemotePlayer`, `PlayerStats`, `Leaderboard`, `SessionPanel`.
- **Moderation / anti-cheat names:** `BanList`, `FairPlay`, `Distrusted`, `Strike`, `Staff`, `Vouch`, `Pardon`, `ModOrders`, `ReportPanel`, `KillGift`.
- Libraries present in metadata: XR Interaction Toolkit, Epic Online Services (+ Oculus sample), strings for Fusion/Mirror (a string match is not proof they are used).

## What this means for the plan
1. The game has a ban/fair-play system. Test **offline** (airplane mode) as planned; do not go online with a patched build.
2. A real class list needs a metadata-v108-capable tool, or parsing the metadata by hand. Next step, not started.
3. An in-VR menu cannot be written against real class names until step 2 works.
4. Root (Singularity) is not needed for re-signing and installing; it may be needed to install over a differently-signed copy without losing data. Not verified.
