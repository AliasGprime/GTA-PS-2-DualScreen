# GTA - PS 2 DualScreen

**The five PS2-era *Grand Theft Auto* games on a dual-screen Android handheld: the game on the top screen, a live
PDA (map, radar, weapons, radio, stats, cheats) on the bottom one.**

[![Latest release](https://img.shields.io/github/v/release/AliasGprime/GTA-PS-2-DualScreen?label=stable)](https://github.com/AliasGprime/GTA-PS-2-DualScreen/releases/latest)
[![Newest build](https://img.shields.io/github/v/release/AliasGprime/GTA-PS-2-DualScreen?include_prereleases&label=newest%20%28beta%20included%29)](https://github.com/AliasGprime/GTA-PS-2-DualScreen/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue)](COPYING.GPLv3)

An unofficial fan fork of [ARMSX2](https://github.com/ARMSX2/ARMSX2) (the Android PS2 emulator, itself a fork of
[PCSX2](https://pcsx2.net)), made for and tested on the **AYN Thor**. Launcher in **English and French**.

<p align="center">
  <img src="los-santos-link/screenshots/in-game-pda.webp" width="640"
       alt="San Andreas on the top screen, CJ on Grove Street; on the bottom screen the PDA with the radar, day, clock, money, wanted stars and weapon">
  <br><em>San Andreas on the top screen, the PDA on the bottom one</em>
</p>

> [!IMPORTANT]
> **No game and no BIOS is included, and none will be provided.** You need your own legal copy of each game and, for the
> PS2 versions, a BIOS dumped from your own PlayStation 2.

**Contents:**
[Features](#features) ·
[Supported games](#supported-games) ·
[What you need](#what-you-need) ·
[Installation](#installation) ·
[Using the launcher](#using-the-launcher) ·
[Using the PDA](#using-the-pda) ·
[Recommended settings](#recommended-settings) ·
[Troubleshooting](#troubleshooting) ·
[Updates](#updates) ·
[Building](#building-from-source) ·
[Credits and thanks](#credits-and-thanks) ·
[Legal](#legal)

## Features

- **One launcher, five games**: *GTA III*, *Vice City*, *San Andreas*, *Liberty City Stories* and *Vice City Stories*.
- **A live PDA on the second screen**, based on [SA Companion](https://github.com/Gamersmood/SA-Companion) and built into
  the app: nothing else to install, no mod to add to the game.
- **The game's own HUD can be hidden**, which leaves the top screen to the picture.
- **PS2 and PSP versions** of the two *Stories* games: [PPSSPP](https://www.ppsspp.org) is built in, separate from any
  PPSSPP app you already have.
- **Fast loading**: the emulator runs at full speed during loading screens, then returns to normal speed. On the Thor, a
  San Andreas load goes from about 18 s to 9 s, and Vice City Stories PSP reaches its world in 6 s instead of 31 s.
- **Recommended settings for each game**, measured on the Thor and applied from one window: widescreen, fixes,
  performance, and 60 FPS if you want it.
- **Installs next to the official ARMSX2**, with its own settings and memory cards.

<p align="center">
  <img src="los-santos-link/screenshots/choose-your-game.webp" width="640"
       alt="The game choice: five panels on the top screen, San Andreas selected; its setting, hero and story on the bottom screen">
  <br><em>The game choice, with a description of the selected game on the bottom screen</em>
</p>

## Supported games

The launcher reads the disc itself, so **file names don't matter**, but the version does.

| Game | Console | USA | Europe |
|---|---|---|---|
| **GTA III** | PS2 | **v1.40** (SLUS-20062) | v1.40, v1.60 (SLES-50330) |
| **Vice City** | PS2 | **v1.40**, v2.01, v3.00, v4.00 (SLUS-20552) | v1.50, v2.03, v3.00 (SLES-51061) |
| **San Andreas** | PS2 | **v1.03**, v3.00 (SLUS-20946) | v1.03, v2.01 (SLES-52541) |
| **Liberty City Stories** | PS2 | **v1.01** (SLUS-21423) | v1.01 (SLES-54135) |
| | PSP | v1.05, v2.00, v3.00 (ULUS-10041) | v1.05, v2.00, **v3.00** (ULES-00151) |
| **Vice City Stories** | PS2 | **v1.00** (SLUS-21590) | v1.00 (SLES-54622) |
| | PSP | ULUS-10160 | **ULES-00502** |

- **In bold: supported by the stable release, v1.4.0.** The others need
  [v1.5.0-beta.1](https://github.com/AliasGprime/GTA-PS-2-DualScreen/releases/tag/v1.5.0-beta.1) or newer. (v1.4.0 starts
  the USA PSP versions, but without the PDA.)
- Of the versions the beta adds, these were checked in game on the Thor: San Andreas (all), Vice City Europe, GTA III
  Europe, Liberty City Stories PS2 Europe and PSP. The rest are recognised but not checked in game yet.
- **File formats**: `.iso`, `.cso`, `.zso`, `.chd` and `.bin` for PS2; `.iso`, `.cso` and `.chd` for PSP. `.cso` and
  `.zso` discs for PS2 need the beta.

## What you need

- **A 64-bit ARM Android device** (arm64-v8a) with **two screens**. Everything is designed for the **AYN Thor**, the only
  device it has been tested on.
- **Your own game discs**, as disc images, in one of the versions above.
- **A PS2 BIOS** from your own console: see [Dumping your BIOS](https://armsx2.net/docs/dumping-bios). The PSP versions
  don't use it, but the first setup asks for one.

## Installation

### 1. Prepare your files

1. Dump your BIOS and your discs from your own console and games.
2. On the device, put all the games in **one folder**, PS2 and PSP together. Don't use subfolders. For example:

   ```
   GTA PS2DS/
   ├── bios/    your PS2 BIOS
   └── roms/    GTA San Andreas.iso, GTA Vice City.iso, GTA LCS (PSP).cso ...
   ```

### 2. Install the app

1. On the device, open the [Releases](https://github.com/AliasGprime/GTA-PS-2-DualScreen/releases) page and download the
   `.apk`: **v1.4.0** is the stable release, **v1.5.0-beta.1** supports more game versions.
2. Open the file. Android asks you to allow installation from this source: accept, then **Install**.

The app is called **GTA - PS 2 DualScreen**.

### 3. First setup

The first launch walks you through these pages:

| Page | What to do |
|---|---|
| Storage | Choose where the emulator keeps its data |
| BIOS | Pick the folder with your BIOS, then the BIOS |
| **Games folder** | Pick the folder with your discs. Each game found gets a ✓. One game is enough: the others are greyed out in the launcher |
| Performance | Keep the proposed setting if you are unsure |
| Graphics driver | Only shown on some devices, and optional |
| **AYN Thor settings** | **Apply** sets the buttons, picture and on-screen messages for the Thor; **Skip** leaves them alone |

When Android asks for **All files access**, allow it: the emulator and the PDA talk to each other through the `PDA` folder
of the internal storage.

### 4. Play

1. Pick a game with ◀ ▶ and press **A**.
2. Open **Recommended settings**, tick what you want and **Apply** (once per game).
3. Choose **PLAY**, then load a save or start a new game. The PDA comes alive as soon as your character is in the world.

> [!TIP]
> **Already playing on ARMSX2?** The two apps don't share anything. To keep your saves, copy your memory card (`.ps2`
> file) from one to the other; the launcher lists yours under **Configurations → Memory cards**.

## Using the launcher

<p align="center">
  <img src="los-santos-link/screenshots/launcher-menu.png" width="720"
       alt="San Andreas menu: PLAY, Recommended settings, Fast loading, PDA - Companion, Configurations, Quit; on the left the state of the game, the BIOS and the PDA">
  <br><em>A game's menu: everything ready on the left, the actions on the right</em>
</p>

Use the d-pad or stick to move, **A** to confirm, **B** to go back; touch works too. **FR | EN** (or **Select**) changes
the language. On the game choice, the **gear** (or ↓) changes the games folder.

The three lights on the left must be green: **Game**, **BIOS** and **PDA**. If you have several versions of a game, the
**Game** line shows how many: tap it, or press ◀ then **A**, to choose one.

| Menu | What it does |
|---|---|
| **PLAY** | Starts the game on the top screen and the PDA on the bottom one |
| **Recommended settings** | Patches and performance settings for this game ([details](#recommended-settings)) |
| **Fast loading** | Full speed during loading screens |
| **PDA - Companion** | Off: the game plays without the PDA and keeps its own HUD |
| **Configurations** | Choose the disc by hand, patches, emulator settings, on-screen messages, memory cards, BIOS |
| **Quit** | Closes the game, the PDA and the app |

**While playing**, the Back button opens the pause menu: resume, settings, save states, and close the game. In a PSP
version, **L2** opens PPSSPP's own menu, and its **Exit** returns to the launcher.

## Using the PDA

The PDA is touch only. It never takes over the pad, so you can tap it while playing.

| To do this | Tap |
|---|---|
| Open the big map | The **map** icon |
| Set a waypoint | On the big map, drag the place under the **crosshair** in the middle, then tap. Tap again to remove it. It also shows up in the game |
| Change weapon | The **weapon**, then another one on the wheel |
| Change the radio station | The two **red buttons** of the radio, bottom left while you are in a car |
| See CJ's stats | The **bars** icon (San Andreas) |
| Open the settings | The red **PDA** tag, top left |
| Use a cheat | The **disk** icon, then a cheat in the list. Turn **ENABLE CHEATS** on in the settings first |
| Change the wanted level | The **stars** (needs ENABLE CHEATS) |
| Show or hide the game's HUD | **GAME HUD** in the settings |

The left half of the ring around the radar is your health. The settings also hold the radar's zoom and rotation, and two
themes: *San Andreas* and *Classic*.

> [!NOTE]
> On PS2, cheats are button sequences: the app presses them for you, which takes 1 to 2 seconds.
> **Don't touch the pad during that time**, or the game won't recognise the code.

### What the PDA shows

| | San Andreas | Vice City | III | LCS | VCS |
|---|:-:|:-:|:-:|:-:|:-:|
| Map, radar, icons, district names | ✅ | ✅ | ✅ | ✅ | ✅ |
| Waypoint | ✅ | ✅ | ✅ | ✅ | ✅ |
| Health, money, wanted level, clock | ✅ | ✅ | ✅ | ✅ | ✅ |
| Weapons and ammo, weapon change | ✅ | ✅ | ✅ | ✅ | ✅ |
| Radio station and radio change | ✅ | ✅ | ✅ | ✅ | ✅ |
| Cheats, hidden game HUD | ✅ | ✅ | ✅ | ✅ | ✅ |
| Day of the week | ✅ | – | – | – | – |
| Weather | – | ✅ | ✅ | ✅ | ✅ |
| CJ's stats, gang territories | ✅ | – | – | – | – |

## Recommended settings

Each game has its own list. **Ticked = on**: tick or untick, then **Apply**. Nothing is ticked on a fresh install, and
the settings apply to that game only.

| Setting | For |
|---|---|
| Widescreen 16:9 | All PS2 games |
| Black bars, blur and interlacing removed | Depending on the game and version |
| Silentpatch Lite Fixes, outlined subtitles | San Andreas USA |
| Separate IOP thread, GS multi-threading off, 2x resolution | All PS2 games |
| EE Overclock 180% | All PS2 games but Liberty City Stories |
| 4x resolution, camera on the right stick | PSP versions |
| **60 FPS** (50 FPS on European discs), optional | All PS2 games |

With the 60 FPS patch, these settings bring San Andreas, Vice City and III from 43-54 to about **58-59 fps** in busy
streets on the Thor.

> [!WARNING]
> **60 FPS is smoother but demanding**: it uses much more battery and makes the device run hot. Leave it unticked for long
> sessions away from a charger.

## Troubleshooting

| Problem | What to check |
|---|---|
| **A game is greyed out** | Its disc isn't in the games folder (subfolders aren't read), or it isn't a [supported version](#supported-games). v1.4.0 supports fewer versions than the beta. Pick the folder again with the **gear** |
| **"The PS2 BIOS is missing"** | Add it in **Configurations → BIOS** |
| **The PDA stays on its waiting screen** | Load a save: it only starts once you are in the world. Then check that **PDA - Companion** is On and that the app has **All files access** in Android's settings |
| **The game has no HUD** | Turn **GAME HUD** on in the PDA's settings. In San Andreas you can also turn *HUD* and *Radar* back on in the game's Display menu |
| **A cheat does nothing** | Don't touch the pad while the code is being entered, then try again |
| **The game stutters at 60 FPS** | Apply the other recommended settings too, or untick 60 FPS |
| **An update won't install** | It must come from this repository's Releases: Android refuses an APK signed by someone else |

The file `PDA/pda_log.txt` in the internal storage says which game and version the app recognised; it is the first thing to
look at when the PDA doesn't work. Please don't report this fork's problems to the ARMSX2, PCSX2, PPSSPP or SA Companion
projects.

## Updates

At each start, the launcher looks for a new **stable** release here and offers to install it; your settings, memory cards
and games are kept. **Betas** are never offered: install their APK by hand, over the version you have.

This project was called **Los Santos Link** (up to v1.0.3), then **Los Santos DS** (v1.1.0).

## Building from source

You need JDK 21, the Android SDK, NDK 29, Git and Python 3. On Windows, keep the source path short (with `subst`, for example).

```
git clone --recursive https://github.com/AliasGprime/GTA-PS-2-DualScreen.git
cd GTA-PS-2-DualScreen/platforms/android
python3 app/src/main/cpp/3rdparty/shaderc/utils/git-sync-deps
./gradlew assembleGithubDebug
```

`git-sync-deps` downloads the libraries shaderc needs (SPIRV-Tools, glslang...), once per clone. Without it, the build stops
with "SPIRV-Tools was not found". On Windows, use `python` and `gradlew.bat`.

How the bridge between the game and the PDA works, the memory addresses it reads and the layout of the source are in
[`los-santos-link/`](los-santos-link/README.md).

## Credits and thanks

This project only exists because of the work of many other people. **A huge thank you to all of them.**

### The foundations

| Project | What we owe it |
|---|---|
| [**ARMSX2**](https://github.com/ARMSX2/ARMSX2) ([website](https://armsx2.net)) | The Android PS2 emulator this app is built on. GPL-3.0 |
| [**PCSX2**](https://github.com/PCSX2/pcsx2) ([website](https://pcsx2.net)) | More than 20 years of PS2 emulation, which ARMSX2 is based on. GPL-3.0 |
| [**SA Companion**](https://github.com/Gamersmood/SA-Companion) by **Gamersmood** | The PDA itself. Thank you for the permission to build it into this app. [MIT](los-santos-link/SA-Companion-LICENSE.txt) |
| [**PPSSPP**](https://github.com/hrydgard/ppsspp) by **Henrik Rydgård** and contributors | The PSP emulator that runs the PSP versions (v1.20.4, unmodified); its decrypter also helped to study them. GPL-2.0 or later |

### Plugins and patches

| Project | What we owe it |
|---|---|
| [**GTA Remastered for PPSSPP**](https://github.com/Freakler/ppsspp-GTARemastered) by **Freakler** | The right-stick camera in the PSP versions. GPL-3.0 |
| [**RemasteredControls**](https://github.com/TheOfficialFloW/RemasteredControls) by **TheFloW** | The original plugin it is adapted from, with thanks to **Unknown W. Brackets**. GPL-3.0 |
| [**PCSX2 patches**](https://github.com/PCSX2/pcsx2_patches) | The patch database behind the recommended settings |
| [**Gabominated's patch collection**](https://github.com/Gabominated/PCSX2) | More patches, listed in the patch manager |

The patches offered for these games were written by **PeterDelta**, **asasega**, **Snake356**, **Boludoz**,
**someother1ne**, **nemesis2000**, **CRASHARKI**, **Some Chump**, **Mensa**, **DanielSantos**, **ThirteenAG**,
**kesterstudios** and **Silent**, whose SilentPatch inspired the San Andreas fixes.

### Research and tools

| Project | What we owe it |
|---|---|
| [**gtasa-pc-matching**](https://github.com/Yexclsv25/gtasa-pc-matching) by **Yexclsv25** | The San Andreas PC decompilation the PS2 addresses were checked against, and the model for the bridge to the PDA. GPL-3.0 |
| **re3** and **reVC** | The reverse engineering of GTA III and Vice City, used to check their data layouts |
| [**GTA BOOM**](https://www.gtaboom.com/gta-vice-city-cheats/) | The list of Vice City's button codes |
| [**Capstone**](https://www.capstone-engine.org) | The disassembler used to study the games' code |
| [**Claude Code**](https://claude.com/claude-code) by Anthropic | The AI assistant used to write much of this fork's code and documentation |

### Fonts and artwork

- The PDA's lettering uses **Pricedown** (Typodermic Fonts), **Beckett**, **Futura**, **Bank Gothic**, **URW Gothic** and
  **Savoyard**, as supplied with SA Companion.
- The *Grand Theft Auto* logos, artwork, San Andreas map and icons are the work of **Rockstar Games**.

Thanks as well to the authors of the many libraries these emulators rely on (see [`3rdparty/`](3rdparty) and the
[Android licences](platforms/android/app/src/main/assets/licenses/android.html)), to **AYN** for the Thor, and to
**Rockstar Games** for five games people still love to play.

*Is your work used here and missing from this list? That is a mistake, and it will be gladly corrected.*

## Legal

- This is a free fan project, **not affiliated with or endorsed by** Rockstar Games, Take-Two Interactive, Sony, AYN, or the
  ARMSX2, PCSX2, PPSSPP and SA Companion projects.
- *Grand Theft Auto* and the names of its games are trademarks of Take-Two Interactive. The logos, artwork, map and icons
  shown in the app remain the property of their owners.
- **No game and no BIOS is included.** For GTA III, Vice City and the *Stories* games, the PDA's map and icons are read on
  your device from your own disc.
- The code is under the [GNU GPL v3](COPYING.GPLv3), like ARMSX2 and PCSX2. PPSSPP is under the GPL v2 or later, and SA
  Companion's code under the [MIT licence](los-santos-link/SA-Companion-LICENSE.txt).
