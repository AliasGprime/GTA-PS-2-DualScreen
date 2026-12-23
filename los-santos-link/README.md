# GTA - PS 2 DualScreen: the five PS2 GTAs + SA Companion on the AYN Thor

A version of the ARMSX2 emulator (an Android adaptation of PCSX2, GPL-3.0) with a bridge to the
**SA Companion** PDA ([Gamersmood/SA-Companion](https://github.com/Gamersmood/SA-Companion), MIT, used
with its author's permission), which is built into the app. The game runs on the top screen; the
PDA runs on the bottom screen and shows the map, the radar icons, stats, weapons and so on.

Formerly **Los Santos DS** (v1.1.0) and **Los Santos Link** (up to v1.0.3): same app, updates install over it.

Five games are supported, each dumped from your own disc. The first version of each game works from v1.4.0; the
others need v1.5.0 or newer.

| Game | Version | Serial | ELF CRC |
|---|---|---|---|
| GTA III | USA v1.40 | SLUS-20062 | 5E115FB6 |
| | Europe v1.40 | SLES-50330 | 021396FD |
| | Europe v1.60 | SLES-50330 | 581954FC |
| GTA Vice City | USA v1.40 | SLUS-20552 | 20B19E49 |
| | USA v2.01 | SLUS-20552 | 9E312BAF |
| | USA v3.00 and v4.00 (same program) | SLUS-20552 | 248E6126 |
| | Europe v1.50 | SLES-51061 | C498A04F |
| | Europe v2.03 | SLES-51061 | CFCB0D20 |
| | Europe v3.00 | SLES-51061 | 26954C46 |
| GTA San Andreas | USA v1.03 | SLUS-20946 | 399A49CA |
| | USA v3.00 | SLUS-20946 | 2C6BE434 |
| | Europe v1.03 | SLES-52541 | A1B3F232 |
| | Europe v2.01 | SLES-52541 | B440A8FE |
| GTA Liberty City Stories | USA v1.01 | SLUS-21423 | 7EA439F5 |
| | Europe v1.01 | SLES-54135 | D693D4CF |
| GTA Vice City Stories | USA v1.00 | SLUS-21590 | 4F32A11F |
| | Europe v1.00 | SLES-54622 | B3AD1EA4 |

With any other game (or another version), the emulator behaves exactly like the normal ARMSX2.

Liberty City Stories and Vice City Stories can also be played in their **PSP versions**, in the
[PPSSPP](https://www.ppsspp.org) emulator built into the app (v1.20.4, unmodified, GPL-2.0+), with the PDA too:

| Game | PDA from v1.4.0 | PDA from v1.5.0 |
|---|---|---|
| GTA Liberty City Stories PSP | Europe v3.00, ULES-00151 | Europe v1.05, v2.00; USA v1.05, v2.00, v3.00, ULUS-10041 |
| GTA Vice City Stories PSP | Europe, ULES-00502 | USA, ULUS-10160 |

PPSSPP runs in its own process with its own data (`GTA PS2DS/PSP`), apart from any PPSSPP app you have.

Not every version has been checked in game: see [Supported games](../README.md#supported-games).

## Installation

1. Install the APK from the [latest release](https://github.com/AliasGprime/GTA-PS-2-DualScreen/releases/latest).
   - It is a "debug" build signed with a test key, so Android may ask you to allow installation
     from this source.
   - It shows up as **GTA - PS 2 DualScreen** (sunset-and-palm icon; package `com.armsx2.sacompanion`) and installs
     **alongside** an official ARMSX2 if you already have one. The two apps don't share settings
     or memory cards. To keep your saves, copy the memory card (`.ps2` file) from one to the
     other.
   - Updates: the launcher checks this repository's Releases each time it starts and offers a newer
     stable version in a window (Install / Later). Betas are installed by hand. ARMSX2's own updater is turned off in this build, since
     it would install the official ARMSX2, which has no bridge.
2. Go through the setup (below): storage, PS2 BIOS (taken from your own console), the folder with
   your ISOs.
3. Allow **All files access**: the emulator and the PDA share the folder `/storage/emulated/0/PDA/`,
   which the launcher creates.

The stand-alone SA Companion app is no longer needed (up to v1.0.3 it was installed separately): you
can uninstall it.

## First setup

On first launch, the setup runs in the launcher's colours, with the GTA PS2DS picture:

1. storage and BIOS, as in ARMSX2;
2. **the games folder**: pick the folder that holds your ISOs. Every disc image in it is read (file
   names don't matter) and each game shows ✓ with its file, or ✕ when it is missing or another
   version. You can go on with only one game: the others are greyed out in the game choice. PSP
   copies of the Stories games (`.iso`, `.cso` or `.chd`) go in the same folder. PS2 discs can be `.iso`, `.bin` or `.chd`, and `.cso` or `.zso` from
   v1.5.0. Subfolders are not read;
3. performance;
4. **Recommended settings for AYN Thor**: the emulator settings advised for the Thor (Cross → B,
   Circle → A, Square → Y, Triangle → X, upscale 2x, Blending Accuracy Medium, on-screen messages
   off; for PPSSPP the same buttons, upscale 3x, no on-screen messages and no touch controls), with
   **Apply** and **Skip**. They are applied when the launcher opens;
5. the last confirmation.

## The launcher

The app opens on its own screen instead of ARMSX2's library. It is in French or English: the system
language first (anything but French means English), switched with the FR | EN button top right, or
Select on the pad.

### Game choice

At start, the five games in release order (**III**, **Vice City**, **San Andreas**, **Liberty City
Stories**, **Vice City Stories**), each with its wallpaper and logo. ◀ ▶ picks, A plays; the last game played is preselected. On a two-screen device,
the bottom screen describes the game under the focus.

A game whose ISO is missing (or not the supported version) is greyed out and can't be picked. Each
time the launcher opens, the discs are checked again, so a game added to the folder becomes
available.

The **gear** bottom left (↓ on the pad) opens Settings: **ISO folder** (pick another folder, the
games are looked for again) and **Recommended settings for AYN Thor**.

### Game menu

A green **PLAY** button, then the menu (the On/Off value of a setting is on the right of its line).
When the folder holds several versions of the game (PS2 or PSP, USA or Europe), the **Game** line on the left shows how
many: touch it, or press ◀ then A on the pad, to choose one; PLAY starts the chosen one.
B goes back to the game choice. The **Credits** button bottom left (◀ on the pad) opens the credits
and legal notices.

| Menu | What it does |
|---|---|
| PLAY | Opens the PDA on the bottom screen and starts the game on the top one (needs the BIOS and the right ISO) |
| Recommended settings | A window with a box per setting: **ticked = on**. Tick or untick, then **Apply**: what is ticked is turned on, what is not is turned off, for this game only (**Cancel** changes nothing). Nothing is ticked on a fresh install. The PS2 settings were measured on the Thor, on battery, in a busy street of each game: Widescreen 16:9 and the game's fix patches, a separate IOP thread, GS multi-threading off and EE Overclock 180% (not Liberty City Stories), for about 58-59 fps at the 2x resolution the setup sets. **60 FPS** is optional, with a warning: smoother, but it needs far more power and heats the device. San Andreas also has an optional longer view distance in planes and helicopters: trees and objects x1.5 (file `PDA/sa_view_distance`). PSP versions: 4x resolution (the screen's 1080p, 30 fps held) and the camera on the right stick ([GTA Remastered](https://github.com/Freakler/ppsspp-GTARemastered), bundled). The lists live in `GtaGames` (`ui/sa/GtaGames.kt`) |
| Fast loading | Off by default. When on, the emulator runs at full speed (no frame limit) during the loading screens and the memory card's "Loading data", then goes back to normal speed. A San Andreas load goes from about 18 s to about 9 s on the Thor; Vice City Stories PSP reaches its world in about 6 s instead of 31 s. The setting is the file `PDA/ps2_turbo_on`, shared by the PS2 and PSP versions |
| PDA - Companion | On by default. Off: PLAY no longer opens the PDA, and the bridge gives the game back its own HUD and radar and writes no data. Read at each game start. The setting is the file `PDA/ps2_pda_off` |
| Configurations | The submenu below |
| Quit | Closes the game, the PDA and the app, and returns to the Android home screen |

| Configurations | What it does |
|---|---|
| Choose the game | Picks this game's ISO by hand; the disc's serial and CRC are checked |
| Patches | ARMSX2's patch manager, limited to this game. The patches enabled here are saved for this game only |
| Recommended settings for AYN Thor | The same window as in the setup; applies only what is missing. The list lives in `ThorPreset` (`ui/sa/SaLauncher.kt`) |
| Emulator Settings | ARMSX2's settings, opened on the Renderer tab (Performance, Audio, Controls and Hotkeys are next to it). For a PSP version: PPSSPP's home screen and its settings |
| On-screen messages | ARMSX2's messages, top left |
| Memory cards | Your saves |
| BIOS | ARMSX2's BIOS manager |

Controls: d-pad or stick to move, A (or Start) to confirm. Touch works too. On the left, three
indicators show the game, the BIOS and the PDA. ARMSX2's own screens (settings, in-game menu) take
the launcher's gold and dusk colours.

What was removed: the library, the side drawer (PS2 mode, arcade, achievements, friends, remote
play, news, textures, patches...), the intro video, and in the in-game menu the Fixes, Options and
Achievements tabs. The code is still in the APK, just unreachable. Switching it off means
`SaLauncher.ENABLED = false` in `ui/sa/SaLauncher.kt`.

## The in-game menu

The pause menu (Back on the console; it pauses the game) is kept short: **Resume**,
**Configurations**, **Close the game**, and the **Load / Manage Saves** card. Configurations opens
the Graphics, Performance and Controls tabs; B (or the ← tile) goes back to the short menu. Swap
Disc, fast forward, reset, GS dump, bug report, the on-screen card, Friends and the peek button are
gone from it. Closing the game brings back the launcher, and the game description on the bottom
screen.

In a PSP version, L2 opens PPSSPP's own pause menu; its **Exit** returns to the launcher.

## The PDA (bottom screen)

SA Companion's PDA, built in: map, radar, stats, weapon wheel, radio, waypoints and cheats, in its
San Andreas or Classic theme. The map, icons and district names follow the game played. For GTA III,
Vice City and the Stories games, they are read on the device from your own disc (radar map, HUD icons, weapon icons,
radio logos, zone names). San Andreas uses the map and icons that come with SA Companion, included in the app like the
launcher's logos and wallpapers; they remain the property of Rockstar Games.

What changed from the stand-alone app:

- It is opened and closed by the launcher, and always reads `PDA/` (no Setup screen, no
  PROTECTED / UNPROTECTED choice, no mod installer and no Auto launch: those were for the Android
  version of the game).
- It is touch only: it never takes the pad focus, so the pad and the console's Back button stay
  with the game (Back opens ARMSX2's quick menu) even after the PDA was touched.
- Cheats: a list of the PS2 game's cheats by category instead of a text field; tap one to use it.
  The Cheats button shows when ENABLE CHEATS is ON in SET.
- Wanted stars on the home screen: tap them to set the wanted level, only with ENABLE CHEATS on.
- The ring around the radar: its left half is the health bar, out of the player's max health now.
- SET: **GAME HUD** ON / OFF shows or hides the game's own HUD and radar.
- In the other games: the weather replaces the day in the top bar, and the San Andreas only pages
  (CJ's stats, gangs) are hidden.
- The pause screen shows the GTA PS2DS picture.

## Playing

1. Open **GTA - PS 2 DualScreen**, pick the game and choose **PLAY**: the PDA opens on the bottom
   screen, the game on the top one. Load your save.
2. As soon as the player is in the world, the PDA comes alive. The file `PDA/pda_log.txt` says which
   game the bridge found, for example:
   ```
   [ps2] SA Companion bridge on (ARMSX2, GTA San Andreas PS2 USA v1.03) ...
   [ps2] MODVERSION 1000
   [ps2] first state.bin written
   ```

## What works

| PDA feature | San Andreas | Vice City | III | LCS | VCS |
|---|---|---|---|---|---|
| Position, heading, health, armour, money, wanted level | yes | yes | yes | yes | yes |
| Time | yes | yes | yes | yes | yes |
| Day / weather | day | weather | weather | weather | weather |
| Statistics (respect, muscle, stamina, driving...) | yes | no (not in the game) | no | no | no |
| Weapons carried with ammo, current weapon, changing weapon | yes | yes | yes | yes | yes |
| Neighbourhood name | yes | yes | yes | yes | yes |
| Gangs present, gang turf map, gang wars | yes | no (not in the game) | no | no | no |
| Map icons (fixed and moving: cars, characters) | yes | yes | yes | yes | yes |
| Waypoint on the map | yes | yes | yes | yes | yes |
| Commands: health, armour, money, wanted level, weather, hour | yes | yes | yes | yes | yes |
| Cheat codes | yes | yes (44 codes) | yes | yes | yes |
| Radio station (shown, and changed from the PDA) | yes | yes | yes | yes | yes |
| Police or ambulance siren on, detonator | yes | no | no | no | no |
| Hiding the game's HUD and radar | yes (Display settings) | yes (the game's HUD flag) | yes | yes | yes |
| Fast loading | yes | yes | yes | yes | yes |

The PSP versions of Liberty City Stories and Vice City Stories have the PDA too: position, map icons,
waypoint, weapons, radio, weather, hour, wanted level, health, cheats (typed on the PSP's buttons), the hidden
HUD and fast loading. In Vice City Stories PSP, the game's HUD comes back while a
message is on the pager, so its text can be read.

Vice City Stories' radio logos can't be read from the disc: the bridge copies them from the game's
memory the first time its pause menu is up, and they show in the PDA from then on.

Commands are direct memory writes. For the radio and weapons, the bridge uses the game's own
mechanisms (the radio retune, the chosen weapon slot), so the music and the weapon really change.

### Hidden HUD

**San Andreas** has no temporary "hide the HUD" switch, only the Display menu settings ("HUD" and
"Radar"), which are saved with the game's settings. When the PDA hides the HUD, the bridge turns
these two options off and keeps your own values in `PDA/ps2_hud_saved.bin`. When the PDA shows
the HUD again, it puts them back, even after closing the emulator. If the HUD stays hidden without
the PDA, turn "HUD" and "Radar" back on in the game's Display menu.

**Vice City**, **III**, **Liberty City Stories** and **Vice City Stories** have a "HUD drawn" flag
the bridge turns off while the PDA shows the HUD; it stays on while the pause menu is up, so the
game's own map keeps its icons. Nothing is saved.

## Cheat codes

On PS2, codes are button sequences. When you tap a cheat in the PDA's list, the PDA sends its PC
word (for example `HESOYAM`) and the bridge presses the matching PS2 buttons on controller 1, which
takes about 1 to 2 seconds. **Don't touch the controller during that time**, or the code won't be
recognised. Vice City's weather has no PS2 code in that list: the bridge sets it directly.

The San Andreas codes (about eighty, with their long PC names) and the other games' ones are built in.
Liberty City Stories' and Vice City Stories' codes were read from the games' own cheat tables.
To add or correct one, create `PDA/ps2_cheats.txt`:

```
# WORD = PS2 buttons (UP DOWN LEFT RIGHT, X O S T for Cross Circle Square Triangle, L1 L2 R1 R2)
HESOYAM = R1 R2 L1 X LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP
```

The log `pda_log.txt` says which codes were found or are missing.

## If it doesn't work

- **A game is greyed out in the game choice**: its ISO is not in the chosen folder, or it is not the
  supported version (see the table at the top). Pick the folder again with the gear.
- **Nothing in `pda_log.txt`**:
  - check that the `PDA` folder exists and that PDA - Companion is On;
  - check that GTA - PS 2 DualScreen has the "All files access" permission;
  - check the game's version against the table at the top.
- **A game stutters with the 60 FPS patch**: check that the other boxes of Recommended settings are
  ticked and applied, or untick 60 FPS.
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
- `platforms/android/pspbridge`: the bridge for the PSP versions, loaded in PPSSPP's process; it reads PPSSPP's
  memory through the symbols PPSSPP exports, so PPSSPP stays upstream's (`3rdparty/ppsspp`, a submodule, built by
  `platforms/android/ppsspp`).
- `platforms/android/third_party/gta_remastered_ppsspp`: the source of the bundled GTA Remastered plugin.
- `platforms/android/app/src/main/java/sacompanion/pda`: SA Companion's PDA (MIT, see
  [`SA-Companion-LICENSE.txt`](SA-Companion-LICENSE.txt)), with its pictures and fonts in `app/src/main/assets`.
- `platforms/android/app/src/main/java/com/armsx2/ui/sa`: the launcher (game choice, menus, recommended
  settings, PS2 / PSP version choice, bottom-screen description), the supported games (`GtaGames.kt`) and the credits page.
- `pcsx2/VMManager.cpp`: two calls (at each frame, and when a new game starts).
- `platforms/android/gradle.properties`: the separate package name and label.
- Rebuilding: in `platforms/android`, once per clone, `python3 app/src/main/cpp/3rdparty/shaderc/utils/git-sync-deps` (it
  downloads the libraries shaderc needs), then `gradlew assembleGithubDebug` (JDK 21, NDK 29, Python 3). The source
  path must be short, for example via `subst Y: "C:\path\to\Los-Santos-DS"`.
- How each memory address was found, for the first version of each game: [San Andreas](addresses-SLUS-20946-v1.03.md),
  [Vice City](addresses-SLUS-20552-v1.40.md), [III](addresses-SLUS-20062-v1.40.md),
  [Liberty City Stories](addresses-SLUS-21423-v1.01.md) and [Vice City Stories](addresses-SLUS-21590-v1.00.md).
- And for the other versions: [San Andreas](addresses-SA-versions.md), [Vice City](addresses-VC-versions.md),
  [III](addresses-III-versions.md), [the Stories games on PS2](addresses-Stories-versions.md) and
  [on PSP](addresses-PSP-versions.md).
