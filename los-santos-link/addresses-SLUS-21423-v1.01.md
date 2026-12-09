# GTA Liberty City Stories PS2 — USA v1.01 (SLUS-21423, ELF CRC 7EA439F5)

Found by reading the ELF (gp = 0x3D6EF0, set in crt0 at 0x1C6C18), the cheat functions and two EE memory dumps.
Virtual address = ELF file offset + 0xFF000. Used by `vc::LCS_DEF` in `pcsx2/SACompanion.cpp`.

## Player
| What | Address / offset | Where it comes from |
|---|---|---|
| PlayerInFocus (u8) | 0x3D9BC8 | FindPlayerPed 0x107368 |
| CPlayerInfo array | 0x408E40, 0x190 bytes each; +0 the ped | FindPlayerPed |
| money (s32) | PlayerInfo + 0xBC | money cheat 0x16DB40 (+250000) |
| position | ped + 0x30 (matrix at +0, forward at +0x10) | |
| health (float) | ped + 0x4B8 | health cheat 0x16D0D8 |
| armour (float) | ped + 0x4BC | armour cheat 0x16DBF0 |
| vehicle | ped + 0x534, in a vehicle while ped + 0x538 is set | FindPlayerVehicle 0x107278 |
| weapon slots | ped + 0x594, 10 slots of 28 bytes: type +0, state +4, clip +8, ammo +0xC | CPed::GiveWeapon 0x1E1180 |
| current slot (s8) | ped + 0x6B8 | SetCurrentWeapon 0x1E13A0 |
| chosen slot (s8) | ped + 0xB64 | ProcessWeaponSwitch 0x34BE08 |
| CWanted (inside the ped) | ped + 0x7F0: chaos +0, level +0x20 | wanted cheats 0x16DC90 / 0x16DD40 → SetWantedLevel 0x2F4D00 |
| wanted chaos per level | 0, 70, 200, 570, 1220, 2420, 4820 | 0x2F4C48 |
| maximum wanted level / chaos | 0x3D829C / 0x3D82A0 | 0x2F4DA8 |

Weapon numbers are Vice City's (0 fist … 36 camera): the weapon cheats (0x16C838, 0x16CA70, 0x16CC80) give
1, 5, 15, 17, 19, 22, 27, 28, 31.

## World
| What | Address | Where it comes from |
|---|---|---|
| clock hours / minutes (u8) | 0x3D9B74 / 0x3D9B80 | |
| weather old / new / forced (s16) | 0x3D9CAA / 0x3D9CAC / 0x3DA190 | ForceWeatherNow 0x325728, update 0x324C50 |
| weather cheats | 0 sunny, 1 cloudy, 2 rain, 3 fog, 4 extra sunny | 0x16DDD0 … 0x16DFF0 |
| ped pool | 0x3D5AE8, 0xCD0 bytes | |
| vehicle pool | 0x3D5AEC, 0x780 bytes | |
| object pool | 0x3D5AF8, 0x220 bytes | |
| HUD draw flag (s32, 1 = drawn) | 0x3D9C84 | CHud::Draw 0x23F438, DrawBlips 0x117C08 |
| pause menu up (s32, 1) | 0x3D9CB4 | CHud::Draw (0x241F90); 0x43BBF0 + 0xE4 is not it: DrawBlips skips while that one is 1 |

## Radar
- Traces: 0x3F6360, 75 × 0x50 bytes (CRadar::SetCoordBlip 0x119120): colour +0, type +4 (1 car, 2 char, 3 object,
  4 coords), handle +8, 2D position +0xC, its z +0x14, 3D position +0x20 (vec4), index +0x30 (u16), dim +0x32,
  in use +0x33, short range +0x34, radius +0x38 (float), scale +0x3C (u16), display +0x3E (u16), sprite +0x40 (s16).
- Sprites: CRadar::LoadTextures 0x115548 loads them in order into 0x3D9478 (8 bytes each); the sprite number is that
  order plus one (table of pointers 0x388FC8, 0 = none): 1 radar_centre, 2 arrow, 3 radar_north, 16 gun,
  19 radar_save, 25 property, 27 spray, 30 phone, 31 radar_8Ball … 45 radar_powerup, 46 mp_base … 53 mp_targetplayer.

## Cheats
CCheat checker 0x16F030: each code is 8 bytes at 0x389258 + 16 n, stored most recent button first, each byte
plus a per-position key (2, 5, 10, 1, 7, 6, 10, 11). Letters: U D L R, S square, T triangle, C circle, X cross,
1 L1, 2 R1.

| Code | Effect |
|---|---|
| UP S S DOWN LEFT S S RIGHT | weapons 1 (0x16C838) |
| UP O O DOWN LEFT O O RIGHT | weapons 2 (0x16CA70) |
| UP X X DOWN LEFT X X RIGHT | weapons 3 (0x16CC80) |
| L1 R1 T L1 R1 O L1 R1 | $250,000 (0x16DB40) |
| L1 R1 O L1 R1 X L1 R1 | armour (0x16DBF0) |
| L1 R1 X L1 R1 S L1 R1 | health (0x16D0D8) |
| L1 R1 S L1 R1 T L1 R1 | wanted +2 (0x16DC90) |
| L1 L1 T R1 R1 X S O | wanted cleared (0x16DD40) |
| L1 L1 LEFT L1 L1 RIGHT T O | Rhino (0x16D4E8) |

## Art (taken from the disc by the app)
- CHK/PS2/GAME.DTZ: zlib of a relocatable block; the radar sprites, the fist and the HUD bars.
- MODELS/GTA3PS2.IMG: texture blocks ("xet") at 2048-byte boundaries: radar00..63 (128×128, 4-bit, 8×8 grid,
  sea transparent) and each weapon model's block with its 64×64 HUD icon.

## Zones
- GAME.DTZ: 0x38-byte records (name[8], x1 y1 z1 x2 y2 z2, type, level); map zones (type 0, bridges 1) then info zones (type 2). Names from ENGLISH.GXT.

## Not done
- Radio: station byte vehicle + 0x2A0 (0-9, 10 off), presses s32 0x3D0790 (modulo 11), countdown 0x3D96E8 (the button sets 9); logos: GAME.DTZ holds the menu TXD (frontend) as a nested zlib stream (0x4E4A30 in the inflated file): head, doubleclef, kjah, rise, lips106, radiodelmundo, msx, flashback, libertyjam, libertyfree.
