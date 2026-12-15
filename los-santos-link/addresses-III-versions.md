# GTA III: the European versions

The bridge (pcsx2/SACompanion.cpp, `III_VERSIONS`) knows three GTA III builds.

| Version | Serial | ELF CRC (PCSX2) | gp |
|---|---|---|---|
| USA v1.40 (reference) | SLUS-20062 | 5E115FB6 | 0x41AE70 |
| Europe v1.40 | SLES-50330 | 021396FD | 0x41C0F0 |
| Europe v1.60 | SLES-50330 | 581954FC | 0x41C370 |

## Method

As for San Andreas and Vice City (addresses-SA-versions.md): each global of `III_DEF` found in the European builds
by the code that uses it (5 to 40 matches each, all agreeing); 34 of 34 addresses check against `IiiVersion`'s
blocks. The field offsets `III_DEF` uses are the same in the matching code of the European builds.

## Addresses

| Field | USA v1.40 | Europe v1.40 | Europe v1.60 |
|---|---|---|---|
| signature (FindPlayerPed) | 0x291560 | 0x292050 | 0x292190 |
| signature (FindPlayerPed) | 0x291564 | 0x292054 | 0x292194 |
| players | 0x510380 | 0x511600 | 0x511880 |
| playerInFocus | 0x4169D8 | 0x417C60 | 0x417EE0 |
| maxWantedLevel | 0x4143F8 | 0x415688 | 0x415908 |
| clockHours | 0x4166E4 | 0x417964 | 0x417BE4 |
| clockMinutes | 0x4166E8 | 0x417968 | 0x417BE8 |
| poolPeds | 0x416858 | 0x417AE0 | 0x417D60 |
| poolVehicles | 0x41685C | 0x417AE4 | 0x417D64 |
| poolObjects | 0x416868 | 0x417AF0 | 0x417D70 |
| retunePresses | 0x416DA8 | 0x418028 | 0x4182A8 |
| retuneCounter | 0x416DAC | 0x41802C | 0x4182AC |
| weatherOld | 0x416C80 | 0x417F00 | 0x418180 |
| weatherNew | 0x416C84 | 0x417F04 | 0x418184 |
| weatherForced | 0x416C88 | 0x417F08 | 0x418188 |
| traces | 0x509C30 | 0x50AEB0 | 0x50B130 |
| hudDraw | 0x416BE0 | 0x417E60 | 0x4180E0 |

The signature's first word, `lbu a0, PlayerInFocus(gp)`, is 0x9384BB68 in the USA build and 0x9384BB70 in both
European ones.

## Discs

The European discs have the same MODELS and DATA files; their English text is TEXT/ENGLISH.GXT (the USA disc's
AMERICAN.GXT), same format, which the PDA reads for the district names.

## Patches (bundled database)

USA: Widescreen 16:9, Remove Blackbars, No-Interlacing, 60 FPS (Remove Blur from the online database).
Europe: Widescreen 16:9, Remove Blackbars, 50 FPS, 480p Mode.
