# GTA - PS 2 DualScreen

**An unofficial fan fork of [ARMSX2](https://github.com/ARMSX2/ARMSX2)** (itself a fork of [PCSX2](https://pcsx2.net)),
turned into a launcher for the five PS2 *Grand Theft Auto* games on dual-screen Android handhelds such as
the AYN Thor:

- *GTA III* (USA v1.40, SLUS-20062), *GTA Vice City* (USA v1.40, SLUS-20552), *GTA San Andreas*
  (USA v1.03, SLUS-20946), *GTA Liberty City Stories* (USA v1.01, SLUS-21423) and *GTA Vice City
  Stories* (USA v1.00, SLUS-21590), picked on a game choice screen at start, and the PSP versions of the two
  Stories games in a built-in [PPSSPP](https://www.ppsspp.org);
- the game runs on the top screen, and [SA Companion](https://github.com/Gamersmood/SA-Companion)'s PDA
  (map, radar, stats, weapons, radio, weather, cheats...) on the bottom one, built into the app (MIT,
  used with its author's permission) and fed live by a bridge in the emulator, for every game;
- a stripped-down launcher (French / English): one folder for the ISOs with a version check,
  recommended AYN Thor settings, recommended settings per game, fast loading screens and the credits.

Formerly **Los Santos DS** (v1.1.0) and **Los Santos Link** (up to v1.0.3).

Everything specific to this fork is described in [`los-santos-link/`](los-santos-link/README.md):
install, how it works, the memory addresses used, and how to build it. APKs are on the
[Releases](https://github.com/AliasGprime/GTA-PS-2-DualScreen/releases) page.

> **Legal.** Fan project, not affiliated with or endorsed by Rockstar Games, Take-Two Interactive, the
> ARMSX2 team or the SA Companion author. *Grand Theft Auto*, *Vice City*, *San Andreas*, *Liberty City Stories* and *Vice City Stories* are trademarks of
> Take-Two Interactive; the game names, map and icons the PDA shows remain their property. No game files
> or BIOS are included: the map and icons are read on the device from your own disc. You need your own legal copy of the games and a BIOS dumped from your own PS2. Like ARMSX2 and PCSX2, this code is under
> the GNU GPL v3 (see [COPYING.GPLv3](COPYING.GPLv3)); PPSSPP is GPL v2 or later; SA Companion's code is MIT (see
> [`los-santos-link/SA-Companion-LICENSE.txt`](los-santos-link/SA-Companion-LICENSE.txt)). Please report problems here, not to the ARMSX2
> project.

---

# ARMSX2 — Native ARM64 JIT Fork of PCSX2
[![All Platforms](https://img.shields.io/github/actions/workflow/status/ARMSX2/ARMSX2/build-all.yml?branch=master&label=All%20Platforms)](https://github.com/ARMSX2/ARMSX2/actions/workflows/build-all.yml)

ARMSX2 is a free and open-source PlayStation 2 (PS2) emulator based on PCSX2. Its purpose is to emulate the PS2's hardware, using a combination of MIPS CPU [Interpreters](<https://en.wikipedia.org/wiki/Interpreter_(computing)>), [Recompilers](https://en.wikipedia.org/wiki/Dynamic_recompilation) and a [Virtual Machine](https://en.wikipedia.org/wiki/Virtual_machine) which manages hardware states and PS2 system memory. This allows you to play PS2 games on your phone, PC, or gaming handheld, with many additional features and benefits.

## Thank You

The ARMSX2 team is eternally indebted to the [PCSX2 project](https://pcsx2.net) it is based on. We are so fortunate to build on their 20 years of hardcore development.

## About This Fork

<img width="1920" height="1080" alt="ARMSX2" src="https://github.com/user-attachments/assets/c4170730-9fc0-4e75-9c66-bb605397a6b2" />

▶️ Watch: [PS2 Emulation on Android Has LEVELED UP](https://www.youtube.com/watch?v=noFBhUGmSYU) (Retro Game Corps)

The upstream PCSX2 project ships an ARM64 *interpreter* build for ARM, but its high-performance **JIT recompilers** (EE, IOP, VU0, VU1, and vtlb fast memory) are x86-64 only. 

**This fork exists to close that gap.** The goal is to preserve the correctness features of 20 years of PCSX2 development, while generating the fastest native ARM performance possible.

**Current status:**
- ✅ EE, VU (COP2, mVU, VU1), IOP jits fully complete with extensive unit test framework
- ✅ Enhanced interpreter with no known accuracy divergence tested against real ps2 hardware
- ✅ hardware-accurate floating point emulation in jit
- ✅ hardware-accurate software renderer
- ✅ Custom Adreno and Mali drivers with corresponding renderer backend

### Why LLMs / AI Were Used

Our development team has seasoned developers with previous compiler experience, credits on shipped PS2 games, and contributions to many emulators for other platforms.
However, we still use AI for development. Our goal is to produce the best emulator we can *by any means*. We are sensitive to the political issues surrounding AI, and we do not want our usage to be considered as a blanket endorsement of the technology.
Still, we're just too passionate about making a good emulator to not use every tool at our disposal, even if it makes us look worse in the eyes of some. This isn't about us, it's about the emulator.

## System Requirements

ARMSX2 targets ARM64 across desktop (macOS, Windows, Linux) and mobile (Android, iOS/iPadOS), all from the single shared core. See [System Requirements](https://armsx2.net/docs/system-requirements) for details, and the [ARMSX2 docs](https://armsx2.net/docs/) for setup guides.

Please note that a BIOS dump from a legitimately-owned PS2 console is required to use the emulator. See [Dumping your BIOS](https://armsx2.net/docs/dumping-bios) and [Importing your BIOS](https://armsx2.net/docs/importing-bios).

## Building

Check out our [github actions](https://github.com/ARMSX2/ARMSX2/actions/workflows/build-all.yml) for the latest build recipe
