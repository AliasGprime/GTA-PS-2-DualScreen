# GTA Vice City PS2 (USA v1.40, SLUS_205.52): memory map for the PDA

Phase 1 for Vice City in GTA - PS 2 DualScreen: the addresses a Vice City bridge needs, found by static
analysis of the executable, as for San Andreas (`addresses-SLUS-20946-v1.03.md`). They hold for
**this exact version** only: serial SLUS-20552, program CRC **20B19E49** (XOR of its 32-bit words,
as PCSX2 computes it).

## Method

- Same tools as for San Andreas: `tools/mips.py` (disassembler + cross-references),
  `tools/offsets_after_call.py` (fields read through a function's return value), and
  `tools/strx.py` (new: where a string is and which functions use it).
- `$gp` = `0x4B1DF0`. The ELF is stripped; landmarks are strings and recognisable code.
- Field offsets were checked against the PC layout (reVC): most of `CPed` is the PC's **+0x14**.

## What was found

| Data | Address / offset | Landmark | Confidence |
|---|---|---|---|
| `CWorld::PlayerInFocus` | 0x4B0DF8 (u8) | `FindPlayerPed` | certain |
| `CWorld::Players` | 0x5C6EC0, **0x16C** (364) per player | `FindPlayerPed` (0x289E50, 543 callers) | certain |
| Money / displayed money | Players+0xA0 / (HUD copy) | `"$%08d"` in `CHud::Draw` (0x2D0CF0) | high |
| Max health / max armour | Players+0x13F / +0x140 (u8) | health/armour pickups (0x185DE0): `min(health + 20, max)` | high |
| Ped: vehicle / in vehicle | +0x3BC (ptr) / +0x3C0 (u8) | `FindPlayerVehicle` (0x289F70) | certain |
| Ped: health / armour | +0x368 / +0x36C (float) | `CHud::Draw` health and armour `"%03d"` (0x2D1FDC, 0x2D2208) | certain |
| Ped: wanted | +0x610 → `CWanted*`; level at +0x20 (s32) | 64 × `lw +0x20` after `lw +0x610` | high |
| Ped: weapons | +0x41C, 10 × 0x18 (type +0, clip +8, total +0xC as the PC) | indexing `slot*24 + 0x41C` | certain |
| Ped: active slot | +0x518 (s8) | PC +0x504 + 0x14, 15 reads after `FindPlayerPed` | high |
| Entity matrix / position | +0x00 matrix (right, forward +0x10, up), position +0x30 | `FindPlayerCoors` (0x28A010) | certain |
| Physical: move speed | +0x6C | `FindPlayerSpeed` (0x289FC0) | high |
| Vehicle: type | +0x2D4 (s32, 2 = ?) | `FindPlayerTrain`-like test (0x289E70) | medium |
| Pools (`CPools`) | peds 0x4B0B9C, vehicles 0x4B0BA0, buildings 0x4B0BA4, treadables 0x4B0BA8, objects 0x4B0BAC, dummies 0x4B0BB0 | `CPools::Initialise` (0x28ED20, pool names) | certain |
| Pool sizes | peds 74 × **0x700**, vehicles 70 × **0x650**, objects 450 × **0x1A0** | the pool constructors (0x28F2D0, 0x28F4E0, 0x28FB00) | certain |
| Clock hours / minutes | 0x4B09F8 / 0x4B09FC (u8) | HUD `"%02d:%02d"` (0x2D31AC) | certain |
| `CRadar::ms_RadarTrace` | 0x5C1160, **75 × 0x38** | loops `< 75`, blip setters 0x292C90 / 0x292EA0 | certain |
| Radar trace fields | +0x00 / +0x04 colour and type (order to check), +0x08 entity handle, +0x0C/+0x10 2D position, +0x14..+0x1C 3D position, +0x24 blip index (u16), +0x26 dim (u8), **+0x27 in use** (u8), +0x2C radius (float), +0x30 scale (u16), +0x32 display (u16), +0x34 sprite (u16) | the setters' stores | high (positions and in-use), medium (the rest) |

## The map

The radar is 8 × 8 tiles of 128 px (`radar00`..`radar63` in GTA3.IMG), extracted from the disc by
the app (`sacompanion.pda.art`). The world it covers is -2000..+2000 on both axes (500 units per
tile), `radar00` at the top left (x -2000, y +2000). To be confirmed with the player's position.

## Code signature (to check the right program is in memory)

| Address | Word | Instruction |
|---|---|---|
| 0x289E50 | 0x9384F008 | `lbu a0, PlayerInFocus(gp)` (`FindPlayerPed`) |
| 0x289E54 | 0x2403016C | `addiu v1, zero, 364` |

## Still to find

- Zones (names for the PDA), weather, radio station (VC has 9 stations + MP3-less "off").
- The loading screen flag (fast loading): `"loadsc%d"` is used at 0x195490, 0x195970 and 0x272A10.
- The HUD / radar switch (`FrontEndMenuManager`), for hiding the game's HUD when the PDA shows it.
- Cheats: VC reads the pad sequence, not typed words; the bridge will need another way in.

## Radio and weather (found for the PDA, 2026-12-08)

| What | Address | Notes |
|---|---|---|
| Vehicle radio station | vehicle + 0x238 (u8) | 0 Wildstyle, 1 Flash FM, 2 K-Chat, 3 Fever 105, 4 V-Rock, 5 VCPR, 6 Radio Espantoso, 7 Emotion 98.3, 8 Wave 103; anything else = off (the bridge writes 10). Found via the FEA_FM display code at 0x300600. |
| Weather: old | 0x4B11BC (s16) | 0 sunny, 1 cloudy, 2 rain, 3 fog, 4 extra sunny, 5 hurricane |
| Weather: new | 0x4B11C0 (s16) | what the PDA shows |
| Weather: forced | 0x4B11C4 (s16) | -1 = not forced |
| CWeather::ForceWeatherNow | 0x2DB930 | writes old, new and forced |
| CWeather::ReleaseWeather | 0x2DB920 | sets forced to -1 |
| Radio retune: presses | 0x4B12C4 (s32) | the radio button adds 1 and sets the countdown to 30 |
| Radio retune: countdown | 0x4B12C8 (s32) | counted down in cMusicManager (0x3028C4); at 0 the game adds the presses to vehicle+0x238 mod 10 (0x300C30, 9 = off) and changes the music. Writing vehicle+0x238 alone does not change what plays. |
| Chosen weapon slot | ped + 0x628 (s8) | CPlayerPed's selected slot. When it differs from the active slot (+0x518), ProcessWeaponSwitch (0x1CC4D0) switches weapons itself. |
| HUD drawn | 0x4B10B4 (u8) | CHud::Draw (0x2D0CF0) draws the whole HUD, radar included, only while it is 1. Only CHud's (re)initialise sets it (to 1), plus a debug pad toggle: no script uses it. The PDA writes 0 to hide the game's HUD. |
| Wanted: chaos | wanted + 0x00 (s32) | CWanted::SetWantedLevel (0x29E490) sets 0/70/200/570/1220/2420/4820 for levels 0-6. UpdateWantedLevel (0x29E5F0) derives the stars (+0x20) from it. |
| Max wanted level | 0x4AD72C (s32) | the level the story allows; 0x4AD730 is the matching max chaos |
| CRadar::SetCoordBlip | 0x292E90 | trace fields: +0 colour (5), +4 type, +8 handle, +0x0C 2D pos, +0x14 3D pos, +0x24 unique number (u16), +0x26 dim, +0x27 in use, +0x28 short range, +0x2C radius, +0x30 scale, +0x32 display (2 = blip only), +0x34 sprite |
| FrontEndMenuManager | 0x5B1AA0 | the pause menu; it is drawn (0x26D130) only while 0x5B1BCD (u8, menu active) is set. 0x4B10B4 also gates CRadar's blips (0x293590), the pause map's too: keep it 1 while the menu is up. |
