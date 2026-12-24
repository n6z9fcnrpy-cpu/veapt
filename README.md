# VEAPT

Local-only mod menu + on-headset loader for **TheNeverEndingWar v1.9** (Quest 2, Unity 6000.6.12f1 IL2CPP, arm64).
Changes your own client only. Test offline or in a private lobby.

## Install (Quest 2, no PC)
1. Download `VEAPT-Loader.apk` from the Releases page and install it (needs the same sideload route you use for other APKs; with root: `su -c pm install /sdcard/Download/VEAPT-Loader.apk`).
2. Root with Singularity (root is lost on reboot).
3. Open **VEAPT** from Unknown Sources -> **Check root** -> **Inject**.
   Inject backs up the original game and your save to `/sdcard/VEAPT`, installs a patched copy signed with a key generated on your headset, and restores your save.
4. Launch the game. **Hold X + the top (index) trigger** to open/close the menu. Backup: hold both grips + both triggers for 0.7 s. Poke buttons with the circled fingertip.
5. **Restore original** puts the untouched game back.

## Menu
COMBAT (god mode, infinite ammo, heal, magazine) - MOVE (speed, super jump, long arms, noclip) - PULL (pull mod, platforms) - SPAWN (heli, car) - VISUAL (ESP, finger circle, camera timer off) - AIM (aim assist) - CURRENT (everything that is on) - SETTINGS.

## Soundboard
Put 16-bit PCM `.wav` files in `/sdcard/VEAPT/sounds` (or your Downloads), press **Sounds** in the loader, then open the **SOUNDS** tab in the menu. Plays on your own headset only.

## If something fails, tell the developer one of
`NO ROOT` - the last `[n/7]` step shown - `ERROR: ...` line - `NO MENU` - `[FAIL] <stage>` on the boot screen - `CRASH ON START` - `<mod name> DOES NOTHING` - `CAN'T CONNECT`.

## Show log
Press **Show log** in the loader: it tells you in plain English what is going on (game stuck on loading? headset cannot reach Epic? menu hidden?), what it suspects, and what to try.

## Logs / settings
`/sdcard/Android/data/com.sef.THEWARRR/files/veapt.log` and `veapt_settings.txt`.

## Honest status
Built and compiled, **not yet tested on a headset**. Everything is resolved by name from the game's IL2CPP metadata at runtime. Items that depend on game internals (vehicle spawn sticking, aim assist, camera timer) are best-effort.
Not included on purpose: kicking/affecting other players, ban or fair-play bypass.

## Build
NDK r27 (`aarch64-linux-android29-clang++`), Gradle 8.10 + AGP 8.7. See `payload/` and `loader/`.
