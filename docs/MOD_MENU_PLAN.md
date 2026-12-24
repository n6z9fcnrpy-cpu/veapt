# TNEW v1.9 mod — plan (saved)  [nothing here is built or compiled yet]

Status: class dump NOT done. Cpp2IL main supports metadata v23-112 (game is v108); the released build only goes to 106.
Next step: .NET SDK (Microsoft, checksum-checked) -> build Cpp2IL from source -> dump -> write real class list into UNDERSTANDING_v1.9.md.
Every item marked (dump) needs real class/method names from that dump. Unknown until then.

## Components
1. Class dump (blocked on SDK + source build)
2. Payload: arm64 native lib (NDK, not installed yet), finds classes by name at runtime via IL2CPP API (no hardcoded offsets)
3. In-VR mod menu
4. Loader APK: root check first (fail clearly), copy installed game APK, add payload, re-sign with our own key, uninstall original, install patched. Backup + restore.

## Menu
- Floating panel, controller combo to open, laser/poke select, trigger click, haptics
- Tabs, toggles, sliders, close; scale/distance; lock position; saved settings
- Drawing: pen per hand, colour, thickness, undo, clear, local only
- Visuals: ESP (dump, off by default, own view only), distance labels (dump), brightness/fog/sky (dump)
- Aim: auto aim (dump, off by default, own aim only, strength + FOV sliders)
- Local tweaks (dump): gun cycling, movement/hand offsets, stats display

## Limits
- Signature can't be kept: uninstall original first, save data may be lost (backup offered)
- Singularity root is temporary: Inject refuses after reboot until re-rooted
- Unknown: runtime signature checks, FairPlay reaction to a patched build
- Test offline / private lobby only

## Will not build
- Kick, ban, unban, anything that acts on other players
- Bypass of ban / fair-play system
- Anything for public servers

## Added by user (all need the dump; none built)
- Style: flat world-space panel, tabs left / toggles middle / description bottom, search + favorites, prev/next pages
- Loading screen: glyph rain (!@#$%^&*()_+-={}[]|\:";'<>?,./~`) locking into the title, real progress bar, failures shown in red
- Spawners: heli, car, others the dump shows; spawn at controller point; delete-last button
- Weapons: infinite ammo / no reload (names seen only: AmmoKind, GunMag, GunFeed), rapid fire, recoil slider
- World: camera 5-min timer off + freeze, day/night, gravity
- Player: speed, jump, arm stretch, heal, GODMODE (unkillable)
- Panic button (all toggles off), per-item favorites, safe-mode
- Dropped by user: video-making tools (free cam, slow-mo, clip/screenshot, spectator cam, hide-in-recording, UI hide)
- Caveat: spawned objects / godmode / infinite ammo may be client-only or may be overridden by the server in multiplayer. Unknown until networking code is read. Nothing that acts on other players.

## Added later by user (VEAPT = name of launcher AND menu)
- Long arms, speed boost, noclip, platforms (GT-style, under hands while button held)
- Pull mod: hold trigger/grip (selectable in Settings) -> pulled toward where hand points
- "Current mods" tab: live list of every mod that is on
- Finger circle on poking fingertip while menu is open
