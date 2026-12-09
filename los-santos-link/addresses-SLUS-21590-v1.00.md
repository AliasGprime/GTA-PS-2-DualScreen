# GTA Vice City Stories — USA v1.00 (SLUS-21590, ELF CRC 4F32A11F)

Addresses used by the PDA bridge (`pcsx2/SACompanion.cpp`, `VCS_DEF`). gp = 0x4D50F0 (set from a0 at 0x1DD844).

## Player
- FindPlayerPed signature: 0x24A430 `lui a0, 0x4d`, 0x24A434 `addiu a1, zero, 400`
- CPlayerInfo array 0x4E4910 (0x190 each), PlayerInFocus 0x4CD128 (u8); money +0xBC, max health +0x174 (u8)
- Ped: health +0x4E4, armour +0x4E8, vehicle +0x480; in a vehicle when the state (+0x8C4, s32) is 50, 51, 55, 57, 58, 60, 63 or 69
- Weapons +0x578 (10 slots of 0x1C: type, -, clip +8, total +0xC), active slot +0x789, chosen slot +0xCC8
- Weapon numbers 0-39: the names at 0x4C3548 (Unarmed … Binoculars) give the order; the weapon table (0x70 each: fire type +0, clip +0x10, model +0x5C, second model +0x60, slot +0x64) confirms it by model: 28 M16 (Assault Rifle), 29 ak47 (AK), 36 bomb (detonator), 37 the helicopter cannon, 38 camera, 39 binoculars. Display names WEAPnn in ENGLISH.GXT (a shop list, not by number)
- CWanted inside the ped at +0x900: chaos +0, level +0x20; chaos per level 0, 60, 200, 570, 1220, 2420, 4820; max level 0x489EE8

## World
- Clock: hours 0x4CD148, minutes 0x4CD149
- Weather (s16): old 0x4CD29E, new 0x4CD2A0, forced 0x4CD608 (0-4)
- Pools (objects, flags, size): peds 0x487A94 (0xD20), vehicles 0x487A98 (0x8C0), objects 0x487AA4 (0x220)
- Radio: vehicle +0x2BA (0-8, 9 off); presses 0x48613C (s32), countdown 0x4E4810

## Radar
- CRadar object: pointer at 0x48F548; traces at +0x280, 75 of 0x30
- Trace: colour +0, type +4, handle +8, position +0x10 (vec4), flags +0x20 (bit 2 in use, bits 5-7 display), radius +0x24, scale +0x28, sprite +0x29 (u8), index +0x2A (u16)
- SetCoordBlip 0x114F00; sprites loaded in 0x110A90 (sprite n = n-th name, the blip table 0x119E00 starts with none)

## HUD and menu
- HUD object: pointer at 0x48F374; draw flag +0x242C (s32, getter 0x31F3A8), radar +0x245C
- Pause menu up: 0x4CD2AC (s32, 1); cleared at start (0x2F48C8), read by the HUD (0x31C8DC)
- 0x6F4D14 is not a menu flag (the blips are skipped while it is 1)

## Disc art
- /GTA3PS2.IMG: "xet" blocks at 2048-byte boundaries; radar00..63 (128x128) and weapon icons (64x64, named as the models); rasters 8 bytes further than LCS's, not swizzled
- /PS2/GAME.DTZ (zlib): radar sprites, fist; zones as LCS (0x38-byte records, from VICE_C), names in /ENGLISH.GXT
- Station logos radio_1..9 ("frontend1") are packed in a way not read yet: the bridge copies them from memory while the pause menu is up (radio_logos.bin)
- Cheats: table at 0x481A70 (36 codes of 16 bytes, checked in 0x283C60), as Liberty City Stories': last button first, byte = button code + offset by position (0, 3, 8, -1, 5, 4, 8, 9); codes L1 0x33, R1 0x34, O 0x45, DOWN 0x46, LEFT 0x4E, RIGHT 0x54, S 0x55, T 0x56, UP 0x57, X 0x5A
- Tank: row 13, UP L1 DOWN R1 LEFT L1 RIGHT R1 (spawns model 246, rhino; vehicle spawner 0x281D90)
