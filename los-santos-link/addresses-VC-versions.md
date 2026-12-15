# Vice City: the other versions

The bridge (pcsx2/SACompanion.cpp, `VC_VERSIONS`) knows six Vice City builds. The disc's USA v4.00 runs v3.00's
program (same ELF, same CRC), so it is covered by that line.

| Version | Serial | ELF CRC (PCSX2) | gp |
|---|---|---|---|
| USA v1.40 (reference) | SLUS-20552 | 20B19E49 | 0x4B1DF0 |
| USA v2.01 | SLUS-20552 | 9E312BAF | 0x4BB470 |
| USA v3.00 and v4.00 | SLUS-20552 | 248E6126 | 0x4BBB70 |
| Europe v1.50 | SLES-51061 | C498A04F | 0x4B2B70 |
| Europe v2.03 | SLES-51061 | CFCB0D20 | 0x4B2A70 |
| Europe v3.00 | SLES-51061 | 26954C46 | 0x4BCC70 |

## Method

As for San Andreas (addresses-SA-versions.md): each global of `VC_DEF` was found in the other builds by matching
the 20-instruction windows that use it in v1.40, immediates masked (5 to 40 matches per address, all agreeing).
The globals move in four blocks per version (the clock; the player in focus, pools and story wanted level; the
radio, weather and HUD flag; the players, traces and menu), which `VcVersion` applies; 90 of 90 addresses check.

The structures do not move: for every field offset `VC_DEF` uses, the loads and stores that use it in v1.40 use
the same offset in the matching code of the other builds (at least 98 % of the matches, the rest unrelated code).

## Addresses

| Field | v1.40 | USA v2.01 | USA v3.00 | Europe v1.50 | Europe v2.03 | Europe v3.00 |
|---|---|---|---|---|---|---|
| signature (FindPlayerPed) | 0x289E50 | 0x28F6A0 | 0x28FA20 | 0x28A9C0 | 0x28A810 | 0x290830 |
| signature (FindPlayerPed) | 0x289E54 | 0x28F6A4 | 0x28FA24 | 0x28A9C4 | 0x28A814 | 0x290834 |
| players | 0x5C6EC0 | 0x5D0CC0 | 0x5D13C0 | 0x5C7D40 | 0x5C83C0 | 0x5D25C0 |
| playerInFocus | 0x4B0DF8 | 0x4BA480 | 0x4BAB80 | 0x4B1C78 | 0x4B1B78 | 0x4BBD80 |
| maxWantedLevel | 0x4AD72C | 0x4B6DB4 | 0x4B74B4 | 0x4AE5AC | 0x4AE4AC | 0x4B86B4 |
| clockHours | 0x4B09F8 | 0x4BA078 | 0x4BA778 | 0x4B1878 | 0x4B1778 | 0x4BB978 |
| clockMinutes | 0x4B09FC | 0x4BA07C | 0x4BA77C | 0x4B187C | 0x4B177C | 0x4BB97C |
| poolPeds | 0x4B0B9C | 0x4BA224 | 0x4BA924 | 0x4B1A1C | 0x4B191C | 0x4BBB24 |
| poolVehicles | 0x4B0BA0 | 0x4BA228 | 0x4BA928 | 0x4B1A20 | 0x4B1920 | 0x4BBB28 |
| poolObjects | 0x4B0BAC | 0x4BA234 | 0x4BA934 | 0x4B1A2C | 0x4B192C | 0x4BBB34 |
| retunePresses | 0x4B12C4 | 0x4BA944 | 0x4BB044 | 0x4B2144 | 0x4B2034 | 0x4BC244 |
| retuneCounter | 0x4B12C8 | 0x4BA948 | 0x4BB048 | 0x4B2148 | 0x4B2038 | 0x4BC248 |
| weatherOld | 0x4B11BC | 0x4BA83C | 0x4BAF3C | 0x4B203C | 0x4B1F2C | 0x4BC13C |
| weatherNew | 0x4B11C0 | 0x4BA840 | 0x4BAF40 | 0x4B2040 | 0x4B1F30 | 0x4BC140 |
| weatherForced | 0x4B11C4 | 0x4BA844 | 0x4BAF44 | 0x4B2044 | 0x4B1F34 | 0x4BC144 |
| traces | 0x5C1160 | 0x5CAF60 | 0x5CB660 | 0x5C1FE0 | 0x5C2660 | 0x5CC860 |
| hudDraw | 0x4B10B4 | 0x4BA734 | 0x4BAE34 | 0x4B1F34 | 0x4B1E24 | 0x4BC034 |
| menuActive | 0x5B1BCD | 0x5BB9CD | 0x5BC0CD | 0x5B2A4D | 0x5B30CD | 0x5BD2CD |

The signature's first word is `lbu a0, PlayerInFocus(gp)`, so its value changes with gp: 0x9384F008 (v1.40),
0x9384F010 (USA v2.01, v3.00), 0x9384F108 (Europe v1.50, v2.03), 0x9384F110 (Europe v3.00).

## Discs

The European discs hold the same files as the USA one (AMERICAN.GXT among the five text files, GTA3.IMG,
HUD.TXD, FRONTEN2.TXD, NAVIG.ZON), so the PDA's map, icons and zones are read from them the same way.

## Patches (bundled database)

USA: Widescreen 16:9, Remove Blackbars, 60 FPS. Europe: Widescreen 16:9, Remove Blackbars, 50 FPS, 480p Mode.
