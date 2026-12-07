# Los Santos Link: GTA San Andreas PS2 + SA Companion on the AYN Thor

A version of the ARMSX2 emulator (an Android adaptation of PCSX2, GPL-3.0) with a bridge added for
**SA Companion**. The game runs on the top screen. The PDA app runs on the bottom screen and shows
the map, the radar icons, gang turf, stats and so on.

The bridge only works with **GTA San Andreas USA v1.03 (SLUS-20946)**, dumped from your own disc. With any other
game (or another version), the emulator behaves exactly like the normal ARMSX2.

## Installation

1. Install the APK from the [Releases](https://github.com/AliasGprime/Los-Santos-Link/releases) page (`Los-Santos-Link-v1.0.0.apk`).
   - It is a "debug" build signed with a test key, so Android may ask you to allow installation
     from this source.
   - It shows up as **Los Santos Link** (sunset-and-palm icon; package `com.armsx2.sacompanion`) and installs
     **alongside** an official ARMSX2 if you already have one. The two apps don't share settings
     or memory cards. To keep your saves, copy the memory card (`.ps2` file) from one to the
     other.
   - Updates: from v1.0.1 on, the launcher checks this repository's Releases each time it starts
     and offers a newer version in a window (Install / Later). ARMSX2's own updater is turned off
     in this build, since it would install the official ARMSX2, which has no bridge. v1.0.0 has no
     updater: install v1.0.1 by hand once.
2. In ARMSX2, set up the PS2 BIOS (taken from your own console) and add your game folder, as
   usual.
3. Install the **SA Companion** app ([Gamersmood/SA-Companion](https://github.com/Gamersmood/SA-Companion)).
   The launcher does it: while it is missing, the main menu shows **Installer SA Companion**, which
   downloads the latest release APK from GitHub and opens Android's installer (confirm it; the first
   time, allow the launcher to install apps). Then **Configurer SA Companion** opens it on the bottom
   screen: in its Setup, choose **PROTECTED** mode. That creates the shared folder
   `/storage/emulated/0/PDA/`.
   JOUER then opens SA Companion on the bottom screen by itself, and gives the focus back to the game.
4. Allow ARMSX2 to access files: **All files access** permission, needed to write to `PDA/`.

## The San Andreas launcher

The app opens on its own screen instead of ARMSX2's library. On first launch, the setup wizard
runs in the launcher's sunset theme: storage, BIOS, then the game ISO itself (not a folder). The ISO
is checked on the spot and only GTA San Andreas USA v1.03 (SLUS-20946, ELF CRC 399A49CA) lets you
continue. Then performance.

The launcher and the setup are in French or English: the system language first (anything but French
means English), switched with the FR | EN button top right, or Select on the pad.

The main menu is JOUER, Réglages recommandés pour AYN Thor, Chargements rapides, Configurations and Quitter. Configurations is a submenu
holding every other line below (B or Retour goes back).

| Menu | What it does |
|---|---|
| JOUER | Starts the game (needs the BIOS and the right ISO) |
| Choisir le jeu | Picks the ISO. The launcher first searches the games folder for a file whose name contains "San Andreas", then checks the disc's serial (SLUS-20946) |
| Réglages recommandés pour AYN Thor | Opens a window listing the recommended settings (Cross → B, Circle → A, Square → Y, Triangle → X, upscale 3x, 4 patches), with what is already set ticked; applies only what is missing. The list lives in `ThorPreset` (`ui/sa/SaLauncher.kt`) |
| Chargements rapides | Off by default. When on, the emulator runs at full speed (no frame limit) during the loading screens, up to the end of the progress bar, and the memory card's "Loading data", then goes back to normal speed. A load goes from about 18 s to about 9 s on the Thor. The setting is the file `PDA/ps2_turbo_on` |
| Patches | ARMSX2's patch manager, limited to SLUS-20946. The patches enabled here are saved for this game only |
| Graphismes, Manette, Son, Performances | ARMSX2's settings, reduced to these tabs (plus Hotkeys) |
| Cartes mémoire | Your saves |
| BIOS | ARMSX2's BIOS manager |
| Quitter | Closes the app, sends SA Companion off the bottom screen (back to its home) and returns to the Android home screen. Android does not let another app close SA Companion outright, so it stays in the background |

Controls: d-pad or stick to move, A (or Start) to confirm. Touch works too. On the left, three
indicators show the game, the BIOS and the PDA folder.

What was removed: the library, the side drawer (PS2 mode, arcade, achievements, friends, remote
play, news, textures, patches...), the intro video, and in the in-game menu the Fixes, Options and
Achievements tabs. The code is still in the APK, just unreachable. Switching it off means
`SaLauncher.ENABLED = false` in `ui/sa/SaLauncher.kt`.

## The in-game menu

The pause menu (it pauses the game) wears the launcher's colours and is kept short: **Resume**,
**Configurations**, **Close the game**, and the **Load / Manage Saves** card. Configurations opens
the Graphics, Performance and Controls tabs; B (or the ← tile) goes back to the short menu. Swap
Disc, fast forward, reset, GS dump, bug report, the on-screen card, Friends and the peek button are
gone from it.

## Playing

1. Start SA Companion on the bottom screen.
2. Open **Los Santos Link** on the top screen, choose **JOUER**, then load your save.
3. As soon as CJ is in the world, the PDA comes alive. The file `PDA/pda_log.txt` contains:
   ```
   [ps2] SA Companion bridge on (ARMSX2, GTA San Andreas PS2 USA v1.03) ...
   [ps2] MODVERSION 1000
   [ps2] first state.bin written
   ```

## What works

| PDA feature | Status |
|---|---|
| Position, heading, health, armour, money, wanted level | yes |
| Time, day, statistics (respect, muscle, stamina, driving...) | yes |
| Weapons carried with ammo, current weapon | yes |
| Neighbourhood name, gangs present | yes |
| Map icons (fixed and moving: cars, characters) | yes |
| Gang turf map, gang wars | yes |
| Commands: health, armour, +$250,000, wanted level, weather, hour | yes (direct memory writes) |
| Changing weapon | yes (switches the active slot) |
| Waypoint on the map | yes (a waypoint icon added to the radar) |
| Cheat codes | yes, typed on the emulated controller as the PS2 button sequence (see below) |
| Radio station (shown, and changed from the PDA) | yes, in a vehicle with a radio |
| Police or ambulance siren on | yes |
| Detonator | yes, on foot: the bridge takes out the detonator and presses Circle (fire) |
| Hiding the game's HUD and radar when the PDA shows them | yes (see below) |

### Hidden HUD

The PS2 game has no temporary "hide the HUD" switch, only the Display menu settings ("HUD" and
"Radar"), which are saved with the game's settings. When the PDA hides the HUD, the bridge turns
these two options off and keeps your own values in `PDA/ps2_hud_saved.bin`. When the PDA shows
the HUD again, it puts them back, even after closing the emulator. If the HUD stays hidden without
the PDA, turn "HUD" and "Radar" back on in the game's Display menu.

## Cheat codes

On PS2, codes are button sequences. When the PDA sends a code (for example `HESOYAM`), the bridge
presses the matching buttons on controller 1, which takes about 1 to 2 seconds. **Don't touch the
controller during that time**, or the code won't be recognised.

About thirty codes are built in. To add or correct one, create `PDA/ps2_cheats.txt`:

```
# WORD = PS2 buttons (UP DOWN LEFT RIGHT, X O S T for Cross Circle Square Triangle, L1 L2 R1 R2)
HESOYAM = R1 R2 L1 X LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP
```

The log `pda_log.txt` says which codes were found or are missing.

## If it doesn't work

- **Nothing in `pda_log.txt`**:
  - check that the `PDA` folder exists;
  - check that ARMSX2 has the "All files access" permission;
  - check that the game is the USA v1.03 version (the game title in ARMSX2 shows `SLUS-20946`).
- **The game is detected but the values look wrong**: an address is probably incorrect. Send me
  `pda_log.txt` and a description of what's wrong (for example: "the money shows 0").
- The ARMSX2 log (Settings → Advanced → Log) contains the `SACompanion:` lines.

## Publishing a new version

1. Raise `SaUpdater.VERSION` in `platforms/android/app/src/main/java/com/armsx2/ui/sa/SaLauncher.kt`.
2. Build the APK (below) on the same computer, so it is signed with the same key: Android only
   installs an update signed like the installed app (here the debug key, `~/.android/debug.keystore`;
   keep a copy of it).
3. Publish a GitHub release tagged `v` + that version, with the `.apk` attached. Launchers pick it up
   at their next start.

## Source code

- `pcsx2/SACompanion.cpp`: the bridge.
- `pcsx2/VMManager.cpp`: two calls (at each frame, and when a new game starts).
- `platforms/android/gradle.properties`: the separate package name and label.
- Rebuilding: `platforms/android`, then `gradlew assembleGithubDebug` (JDK 21, NDK 29). The source
  path must be short, for example via `subst Y: "C:\path\to\Los-Santos-Link"`.
- [`los-santos-link/addresses-SLUS-20946-v1.03.md`](addresses-SLUS-20946-v1.03.md): how each memory address was found.
