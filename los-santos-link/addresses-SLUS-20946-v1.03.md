# GTA San Andreas PS2 (USA v1.03, SLUS_209.46): memory map for SA Companion

Phase 1 of the "PS2 version in an emulator + SA Companion" project. These are the addresses
the bridge needs, found by static analysis of the executable. They are valid for **this exact
version** (USA v1.03) only. The PS2 has no address randomisation, so they are fixed in the
emulated machine's RAM.

The code-ready version is [`bridge/ps2_sa_v103.h`](bridge/ps2_sa_v103.h).

## Method

- The executable is fully stripped (no symbol table, no class names).
- `tools/mips.py` is a small MIPS R5900 disassembler written for this project, with no
  dependencies. It indexes every reference to an address built with `lui`+`addiu`, `lui`+loads,
  or relative to `$gp`. `$gp` = `0x66B0F0`, set by crt0 at `0x1001C0`; `main` is at `0x245710`.
- Each structure is found from a **landmark** (a string or a recognisable code pattern), then
  checked against the PC decompilation, whose sources give the field order.
- `tools/offsets_after_call.py` counts the fields read through the return value of a function
  (for example after `FindPlayerPed`). This is how the ped offsets were confirmed.

## What was found, and how

| Data | Address / offset | Landmark | Confidence |
|---|---|---|---|
| `$gp` | 0x66B0F0 | crt0 (`move gp, a0`) | certain |
| `CWorld::PlayerInFocus` | 0x66BA74 (u8) | HUD money display | certain |
| `CWorld::Players` | 0x7095D0, 0x1BC per player | `FindPlayerPed` (0x264040, 671 callers) | certain |
| Money / displayed money | Players+0xE4 / +0xE8 | `"$%08d"` in `CHud` (0x2AB850) | high (+0xE8 certain) |
| Wanted record | Players+0x4 → `CWanted*`; level at +0x2C | `FindPlayerWanted` (0x264080) + field count | high |
| Ped: in vehicle | +0x4A5 bit 0 | `FindPlayerVehicle` / `FindPlayerCoors` | certain |
| Ped: vehicle | +0x5CC | same | certain |
| Ped: health / max / armour | +0x580 / +0x584 / +0x588 (float) | access frequency, PC layout +0x40 | high |
| Ped: heading | +0x598 (float, radians) | same | high |
| Ped: type | +0x5D8 | PC layout +0x40, 264 reads | high |
| Ped: weapons | +0x5E0, 13 × 0x1C | indexing code `slot*7*4 + 0x5E0` | certain |
| Ped: active slot | +0x758 (i8) | same | certain |
| Entity position | matrix(+0x14)+0x30, otherwise entity+0x4 | `FindPlayerCoors` | certain |
| Entity model | +0x22 (i16) | 1019 `lh +0x22` | certain |
| Ped / vehicle / object pools | 0x66B918 / 0x66B91C / 0x66B924 | `CPools::Initialise` ("Peds", "Vehicles"...) | certain |
| Pool element sizes | ped 0x810, vehicle 0xA80, object 0x19C | the pool constructors | certain |
| Clock hours / minutes | 0x66B7AC / 0x66B7B0 (u8) | HUD `"%02d:%02d"` | certain |
| Weather old / new / forced | 0x66BD24 / 0x66BD28 / 0x66BD2C (i16) | `ForceWeatherNow` (0x2BDE50) | high (old/new could be swapped; the bridge writes all three) |
| Stats float / int | 0x802160 / 0x8022B0 | `CStats::GetStatValue` (0x2D2980, `slti 82`) | certain |
| `CRadar::ms_RadarTrace` | 0x701F00, 175 × 0x28 | loops `< 175`, `ClearActualBlip` = PC field by field | certain |
| Navigation zones | 0x7B7800 (count u16 0x66BB24) | `FindSmallestZoneForPosition` | certain |
| `ZoneInfoArray` (gang strengths) | 0x7BA7F0, 0x11 per entry | `GetZoneInfo` (0x2944B0, ×17) | certain |
| Gang wars: active (`bGangWarsActive`) | 0x66C7A4 | written only by `SetGangWarsActive` (0x522010) and `InitAtStartOfGame` (0x51DE40); read by the map's turf drawing (0x2ACDA0). Not 0x66C7F4: `Update` (0x51E3E0) sets that one each frame from `IsPlayerOnAMission()` (0x1FA3E0) | certain |
| Gang wars: state, gangs 1/2 | 0x66C7C8, 0x66C7B4, 0x66C7DC | `"GW_YRS"`, `"GW_ATK"`, `StartOffensiveGangWar` | high |
| Gang wars: zone, start position, point of attack | 0x66C7B0, 0x86AAF8, 0x86AB08 | `StartOffensiveGangWar` / `StartDefensiveGangWar` | high |
| `CLoadingScreen::m_bActive` | 0x66CA9C (u8) | set in `CLoadingScreen::Init` (0x592430, loads "loadscs.txd"), cleared in `Shutdown` (0x5925D0) | certain |
| Loading thread stop / done | 0x66CAD8 (u8, set by `Shutdown`) / 0x66CADC (u8, set when the thread draws its last frame) | thread loop 0x593260; artwork and progress bar keep drawing while 0x66CAD8=1 and 0x66CADC=0 (~14 s) | high (seen on device) |

## Found in phase 1b

| Data | Address / offset | Landmark | Confidence |
|---|---|---|---|
| `FrontEndMenuManager` | 0x6FF940 | 40 references; Display option handler 0x23B3A0 (`this`) | high |
| Display "HUD" option | 0x6FF965 (u8, +0x25) | handler flips +0x25 then saves (0x241270); `CHud::Draw` 0x2AFFA0 tests 0x6FF965 and `CTheScripts::bDisplayHud` (0x66B58C) | certain |
| Radar mode | 0x6FF968 (s32): 0 map+blips, 1 blips, 2 off | radar draw 0x2AC760 returns when == 2 | certain |
| `AERadioTrackManager` | 0x881940 | `this` of `GetCurrentRadioStationID` (0x566040) | certain |
| Current station | +0xE1 (s8, -1 → RS_OFF = 12) | `GetCurrentRadioStationID` | certain |
| Retune request | +0x78 (s32, -1 = none); +0x74 when paused | `RetuneRadio` 0x565C50, applied by the service at 0x5671E8 | certain |
| Station enum | police 0, stations 1–11, off 12 (no MP3) | `RS_OFF` returned = 12 | high |
| Vehicle flags | +0x430 (PC +0x428 + 8) | `lbu`/`sb` counts | high |
| Siren `bSirenOrAlarm` | vehicle+0x435 bit 7 | set after `UsesSiren` (0x16BBA0: models 407/416/423/432) | certain |
| `CPlayerPedData::m_nChosenWeapon` | player data (ped+0x4B8)+0x20 (s8, as PC) | `ProcessWeaponSwitch` 0x1A3318 ("chosen = current + 1", wraps at 13) | certain |

Detonator: there is no write for it (the PC calls `RemoveDetonatorProjectiles`). The bridge
selects the detonator slot (weapon type 40) and presses Circle (fire) on the emulated pad.

## Still to find (phase 1b)

- **"On a mission" flag** (`CTheScripts::bAlreadyRunningAMissionScript` or the script variable
  `$ONMISSION`). Only used to filter radar icons.

- **Map waypoint**: the `radar_waypoint` sprite exists, but the PS2 map menu may not have a
  waypoint marker. The Companion can create a coordinate blip instead, by writing an
  `ms_RadarTrace` entry directly.
- **Game timer** (`CTimer::m_snTimeInMilliseconds`): optional, the emulator has its own clock.
- **Cheats**: on PS2 the codes are button sequences, not typed words. The bridge can inject them
  through the emulator's pad. No address needed, only the table of PS2 sequences.

## Companion commands → PS2 writes

| Command | PS2 write |
|---|---|
| Money | `Players[focus]+0xE4` (int) |
| Health / armour | ped+0x580 / ped+0x588 (float) |
| Wanted level | `CWanted+0x2C`. The chaos level must follow, or the game recomputes the level (to check in phase 2). |
| Weather | 0x66BD24, 0x66BD28, 0x66BD2C ← id |
| Radio | `0x881940+0x78` ← station (police 0, 1–11, off 12) |
| Game HUD hidden | `0x6FF965` ← 0, `0x6FF968` ← 2; the player's values kept in `PDA/ps2_hud_saved.bin` |
| Hour | 0x66B7AC (hours), 0x66B7B0 (minutes) |
| Weapon | player data+0x20 ← slot; the game switches itself (writing ped+0x758 alone is undone) |
| Cheats | button sequence on the emulated pad |
| Detonate | detonator slot + Circle on the emulated pad |

## Next step (phase 2)

Fork ARMSX2 (GPL-3.0, based on PCSX2). In the per-frame (vsync) loop, read EE RAM through
`eeMem->Main` and write the same files as the PC port into `/storage/emulated/0/PDA/`
(`state.bin`, `blips.bin`, `movers.bin`, `gangs.bin`, `gangwar.bin`). Then read `pda_in.bin` and
apply the writes above. The game's CRC check (`SLUS-20946`, v1.03) turns the bridge on only for
this version.
