# GTA - PS 2 DualScreen: GTA San Andreas PS2 + SA Companion on the AYN Thor

A version of the ARMSX2 emulator (an Android adaptation of PCSX2, GPL-3.0) with a bridge to the
**SA Companion** PDA ([Gamersmood/SA-Companion](https://github.com/Gamersmood/SA-Companion), MIT, used
with its author's permission), which is built into the app. The game runs on the top screen; the
PDA runs on the bottom screen and shows the map, the radar icons, gang turf, stats and so on.

Formerly **GTA - PS 2 DualScreen** (up to v1.0.3; same app, updates install over it).

The bridge only works with **GTA San Andreas USA v1.03 (SLUS-20946)**, dumped from your own disc. With any other
game (or another version), the emulator behaves exactly like the normal ARMSX2.

## Installation

1. Install the APK from the [Releases](https://github.com/AliasGprime/GTA-PS-2-DualScreen/releases) page (`GTA-PS-2-DualScreen-v1.2.0.apk`).
   - It is a "debug" build signed with a test key, so Android may ask you to allow installation
     from this source.
   - It shows up as **GTA - PS 2 DualScreen** (sunset-and-palm icon; package `com.armsx2.sacompanion`) and installs
     **alongside** an official ARMSX2 if you already have one. The two apps don't share settings
     or memory cards. To keep your saves, copy the memory card (`.ps2` file) from one to the
     other.
   - Updates: the launcher checks this repository's Releases each time it starts and offers a newer
     version in a window (Install / Later). ARMSX2's own updater is turned off in this build, since
     it would install the official ARMSX2, which has no bridge.
2. Set up the PS2 BIOS (taken from your own console) and the game ISO in the setup wizard.
3. Allow **All files access**: the emulator and the PDA share the folder `/storage/emulated/0/PDA/`,
   which the launcher creates.

The stand-alone SA Companion app is no longer needed (up to v1.0.3 it was installed separately): you
can uninstall it.

## The San Andreas launcher

The app opens on its own screen instead of ARMSX2's library. On first launch, the setup wizard
runs in the launcher's sunset theme: storage, BIOS, then the game ISO itself (not a folder). The ISO
is checked on the spot and only GTA San Andreas USA v1.03 (SLUS-20946, ELF CRC 399A49CA) lets you
continue. Then performance.

The launcher and the setup are in French or English: the system language first (anything but French
means English), switched with the FR | EN button top right, or Select on the pad.

The screen fits without scrolling: a green **JOUER** button, then a menu with Réglages recommandés
pour AYN Thor, Chargements rapides, PDA - Companion, Configurations and Quitter (the On/Off value of a
setting is on the right of its line). Configurations is a submenu holding every other line below
(B or Retour goes back). The **Crédits** button bottom left (Left on the pad) opens the credits and
legal notices.

| Menu | What it does |
|---|---|
| JOUER | Opens the PDA on the bottom screen and starts the game on the top one (needs the BIOS and the right ISO) |
| Choisir le jeu | Picks the ISO. The launcher first searches the games folder for a file whose name contains "San Andreas", then checks the disc's serial (SLUS-20946) |
| Réglages recommandés pour AYN Thor | Opens a window listing the recommended settings (Cross → B, Circle → A, Square → Y, Triangle → X, upscale 3x, 4 patches), with what is already set ticked; applies only what is missing. The list lives in `ThorPreset` (`ui/sa/SaLauncher.kt`) |
| Chargements rapides | Off by default. When on, the emulator runs at full speed (no frame limit) during the loading screens, up to the end of the progress bar, and the memory card's "Loading data", then goes back to normal speed. A load goes from about 18 s to about 9 s on the Thor. The setting is the file `PDA/ps2_turbo_on` |
| PDA - Companion | On by default. Off: JOUER no longer opens the PDA, and the bridge gives the game back its own HUD and radar (with your Display settings) and writes no data. Read at each game start. The setting is the file `PDA/ps2_pda_off` |
| Patches | ARMSX2's patch manager, limited to SLUS-20946. The patches enabled here are saved for this game only |
| Graphismes, Manette, Son, Performances | ARMSX2's settings, reduced to these tabs (plus Hotkeys) |
| Cartes mémoire | Your saves |
| BIOS | ARMSX2's BIOS manager |
| Quitter | Closes the game, the PDA and the app, and returns to the Android home screen |

Controls: d-pad or stick to move, A (or Start) to confirm. Touch works too. On the left, three
indicators show the game, the BIOS and the PDA.

What was removed: the library, the side drawer (PS2 mode, arcade, achievements, friends, remote
play, news, textures, patches...), the intro video, and in the in-game menu the Fixes, Options and
Achievements tabs. The code is still in the APK, just unreachable. Switching it off means
`SaLauncher.ENABLED = false` in `ui/sa/SaLauncher.kt`.

## The in-game menu

The pause menu (Back on the console; it pauses the game) wears the launcher's colours and is kept short: **Resume**,
**Configurations**, **Close the game**, and the **Load / Manage Saves** card. Configurations opens
the Graphics, Performance and Controls tabs; B (or the ← tile) goes back to the short menu. Swap
Disc, fast forward, reset, GS dump, bug report, the on-screen card, Friends and the peek button are
gone from it.

## The PDA (bottom screen)

SA Companion's PDA, built in: map, radar, gang turf, stats, weapon wheel, radio, waypoints and
cheats, in its San Andreas or Classic theme. What changed from the stand-alone app:

- It is opened and closed by the launcher, and always reads `PDA/` (no Setup screen, no
  PROTECTED / UNPROTECTED choice, no mod installer and no Auto launch: those were for the Android
  version of the game).
- It is touch only: it never takes the pad focus, so the pad and the console's Back button stay
  with the game (Back opens ARMSX2's quick menu) even after the PDA was touched.
- Cheats: a list of the PS2 game's cheats by category (Player, Weapons, Wanted level, Vehicles,
  Traffic and people, Weather and time) instead of a text field; tap one to use it. The Cheats
  button shows when ENABLE CHEATS is ON in SET.
- The ring around the radar: its left half is the health bar, out of CJ's max health now (100 at
  the start, more as the max-health stat goes up), so full health fills it.
- SET: **GAME HUD** ON / OFF shows or hides the game's own HUD and radar (the PS2 game cannot fade
  it, so the opacity slider became a switch).

## Playing

1. Open **GTA - PS 2 DualScreen** and choose **JOUER**: the PDA opens on the bottom screen, the game on the
   top one. Load your save.
2. As soon as CJ is in the world, the PDA comes alive. The file `PDA/pda_log.txt` contains:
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

On PS2, codes are button sequences. When you tap a cheat in the PDA's list, the PDA sends its PC
word (for example `HESOYAM`) and the bridge presses the matching PS2 buttons on controller 1, which
takes about 1 to 2 seconds. **Don't touch the controller during that time**, or the code won't be
recognised.

About eighty codes are built in (every cheat of the list, and their long PC names). To add or correct one, create `PDA/ps2_cheats.txt`:

```
# WORD = PS2 buttons (UP DOWN LEFT RIGHT, X O S T for Cross Circle Square Triangle, L1 L2 R1 R2)
HESOYAM = R1 R2 L1 X LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP
```

The log `pda_log.txt` says which codes were found or are missing.

## If it doesn't work

- **Nothing in `pda_log.txt`**:
  - check that the `PDA` folder exists and that PDA - Companion is On;
  - check that GTA - PS 2 DualScreen has the "All files access" permission;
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
- `platforms/android/app/src/main/java/sacompanion/pda`: SA Companion's PDA (MIT, see
  [`SA-Companion-LICENSE.txt`](SA-Companion-LICENSE.txt)), with its pictures and fonts in `app/src/main/assets`.
- `platforms/android/app/src/main/java/com/armsx2/ui/sa`: the launcher and the credits page.
- `pcsx2/VMManager.cpp`: two calls (at each frame, and when a new game starts).
- `platforms/android/gradle.properties`: the separate package name and label.
- Rebuilding: `platforms/android`, then `gradlew assembleGithubDebug` (JDK 21, NDK 29). The source
  path must be short, for example via `subst Y: "C:\path\to\Los-Santos-DS"`.
- [`los-santos-link/addresses-SLUS-20946-v1.03.md`](addresses-SLUS-20946-v1.03.md): how each memory address was found.
