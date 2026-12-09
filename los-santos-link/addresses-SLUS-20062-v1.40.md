# GTA III PS2 (USA v1.40, SLUS_200.62): memory map for the PDA

The addresses the bridge (`pcsx2/SACompanion.cpp`, namespace `vc`, table `III_DEF`) reads and writes for
GTA III, found by static analysis of the executable as for Vice City (`addresses-SLUS-20552-v1.40.md`).
They hold for **this exact version** only: serial SLUS-20062, SYSTEM.CNF `VER = 1.40`, program CRC
**5E115FB6** (XOR of its 32-bit words, as PCSX2 computes it).

## Method

- `tools/mips.py`, `tools/strx.py`, `tools/offsets_after_call.py`, as for Vice City.
- `$gp` = `0x41AE70`. The ELF is stripped; landmarks are strings, the cheat code list and recognisable code.
- Most `CPed` fields sit 0x40-0x44 after the PC's (re3). `CWeapon` is 0x14 bytes on the PS2 (0x18 on PC).

## Player and world

| Data | Address / offset | Landmark | Confidence |
|---|---|---|---|
| `CWorld::PlayerInFocus` | 0x4169D8 (u8) | `FindPlayerPed` | certain |
| `CWorld::Players` | 0x510380, **0x114** (276) per player | `FindPlayerPed` (0x291560, 403 callers) | certain |
| Money / displayed money | Players+0xA8 / +0xAC | money cheat adds 250000 to +0xA8 (0x2822C0); `"$%08d"` in `CHud::Draw` reads +0xAC | certain |
| Ped: vehicle / in vehicle | +0x354 (ptr) / +0x358 (u8) | `FindPlayerVehicle` (0x2916A0), `FindPlayerCoors` (0x291740) | certain |
| Ped: health / armour | +0x300 / +0x304 (float) | `CHud::Draw` `"%03d"` (0x2D0120, 0x2D037C) | certain |
| Ped: wanted | +0x560 → `CWanted*`; +0x00 chaos, +0x18 stars (s32) | 38 × `lw +0x18` after `lw +0x560` | high |
| Ped: weapons | +0x3AC, 13 × **0x14** (type +0, state +4, clip +8, total +0xC); slot n holds weapon n | `slot*20 + 0x3AC` | certain |
| Ped: active slot | +0x4B4 (s8) | 17 reads after `FindPlayerPed` | high |
| Ped: chosen slot | +0x578 (s8) | `ProcessWeaponSwitch` (0x1E9DC0): switches when it differs from +0x4B4 | high |
| Entity matrix / position | +0x00 matrix (right, forward +0x10, up), position +0x30 | `FindPlayerCoors` | certain |
| Physical: move speed | +0x94 | `FindPlayerSpeed` (0x2916F0) | high |
| Pools (`CPools`) | peds 0x416858, vehicles 0x41685C, buildings 0x416860, treadables 0x416864, objects 0x416868 | `CPools::Initialise` (0x294D40, "after CPedPool"...) | certain |
| Pool sizes | peds 90 × **0x5B0**, vehicles 70 × **0x650**, objects 450 × **0x1E0** | the pool constructors (0x295680, 0x295720, 0x295910) | certain |
| Clock hours / minutes | 0x4166E4 / 0x4166E8 (u8) | HUD `"%02d:%02d"` (0x2D0F28) | certain |

## Wanted level

| What | Address | Notes |
|---|---|---|
| `CWanted::SetWantedLevel` | 0x2A2A70 | caps the level at the max, then sets the chaos: 0, 60, 220, 420, 820, 1620, 3220 for 0-6 stars (jump table 0x40BA50) |
| Max wanted level | 0x4143F8 (s32) | the level the story allows (6 at boot) |

## Radar

| What | Address | Notes |
|---|---|---|
| `CRadar::ms_RadarTrace` | 0x509C30, **32 × 0x30** | `SetEntityBlip` (0x297A00) loops `< 32` |
| Trace fields | +0 colour, +4 type, +8 entity handle, +0x0C 2D position, +0x14 3D position, +0x20 unique number (u16), +0x22 dim, +0x23 in use, +0x24 radius, +0x28 scale (s16), +0x2A display (u16), +0x2C sprite (u16) | the PC layout | high |
| Radar sprites | 0x416874.. (1 asuka .. 20 weapon) | `CRadar::LoadTextures` (0x29A8D0): radar_asuka, bomb, cat, centre, copcar, don, eight, el, ice, joey, kenji, liz, luigi, north, ray, sal, save, spray, tony, weapon | certain |

The radar map is 8 × 8 tiles of 128 px (`radar00`..`radar63` in GTA3.IMG, water transparent), over the
world -2000..+2000 on both axes, `radar00` at the top left.

## HUD, radio, weather

| What | Address | Notes |
|---|---|---|
| HUD drawn | 0x416BE0 (u8) | `CHud::Draw` (0x2CF5F0) draws only while it is 1 and the camera's cutscene widescreen (0x4F1913) is off; it also gates the radar blips (0x298470). A debug pad toggle flips it. The PDA writes 0 to hide the game's HUD. GTA III's pause menu has no map, so it can stay 0. |
| Vehicle radio station | vehicle + 0x258 (u8) | 0 Head Radio, 1 Double Clef FM, 2 K-JAH, 3 Rise FM, 4 Lips 106, 5 Game FM, 6 MSX FM, 7 Flashback 95.6, 8 Chatterbox FM; 10/11 off |
| Radio retune: presses | 0x416DA8 (**u8**) | the radio button adds 1 (mod 10) and sets the countdown to 30 (0x2F7A20) |
| Radio retune: countdown | 0x416DAC (s32) | at 0 the game steps the station by the presses and changes the music |
| Weather: old / new / forced | 0x416C80 / 0x416C84 / 0x416C88 (s16) | `CWeather::ForceWeatherNow` 0x2DB7B0, `ReleaseWeather` 0x2DB7A0; 0 sunny, 1 cloudy, 2 rain, 3 fog |

## Cheats

The cheat checker (0x2820F0) compares the last buttons pressed with strings at 0x3FB770.. (last button first):
`1` L1, `2` L2, `3` R1, `4` R2, `T` triangle, `C` circle, `S` square, `X` cross, `U` `D` `L` `R` the d-pad.
The bridge types them on the pad as for Vice City (`G3...` words in its table).

## Code signature (to check the right program is in memory)

| Address | Word | Instruction |
|---|---|---|
| 0x291560 | 0x9384BB68 | `lbu a0, PlayerInFocus(gp)` (`FindPlayerPed`) |
| 0x291564 | 0x3C020051 | `lui v0, 0x51` |
