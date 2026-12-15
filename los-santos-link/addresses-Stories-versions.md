# Liberty City Stories and Vice City Stories: the European PS2 versions

The bridge (pcsx2/SACompanion.cpp, `LCS_VERSIONS`, `VCS_VERSIONS`) knows the USA and European PS2 builds.

| Version | Serial | ELF CRC (PCSX2) |
|---|---|---|
| LCS USA v1.01 (reference) | SLUS-21423 | 7EA439F5 |
| LCS Europe v1.01 | SLES-54135 | D693D4CF |
| VCS USA v1.00 (reference) | SLUS-21590 | 4F32A11F |
| VCS Europe v1.00 | SLES-54622 | B3AD1EA4 |

## Method

As for the other games (addresses-SA-versions.md): each global found in the European build by the code that uses
it, immediates masked; the field offsets the Defs use are the same in the matching code.

**Liberty City Stories Europe.** The code that reads the globals is where it was; the data moved +0x200, except
the pools (0x3D5AE8, 0x3D5AEC, 0x3D5AF8) and the story's maximum wanted level, +0x220. That last one is read only
through gp (`lw v0, 0x13AC(gp)` in CWanted::SetWantedLevel, 0x2F4C48): gp is 0x3D6EF0 in the USA build and
0x3D70F0 in the European one (crt0, 0x1C6C18 / 0x1C6C10), where the same load reads 0x13CC(gp), so 0x3D84BC.
The signature's second word, `lbu v1, PlayerInFocus(v1)`, becomes 0x90639DC8.

**Vice City Stories Europe.** The code moved +0x188 (the signature's words are unchanged), every global +0x300,
the pointers to CRadar's and the HUD's objects included (the offsets inside them do not move).

## Discs

The European discs' GAME.DTZ, ENGLISH.GXT and GTA3PS2.IMG have the same sizes as the USA ones, at the same paths
(LCS: CHK/PS2/GAME.DTZ, TEXT/ENGLISH.GXT, MODELS/GTA3PS2.IMG; VCS: PS2/GAME.DTZ, ENGLISH.GXT, GTA3PS2.IMG).

## Patches (bundled database)

Europe: Widescreen 16:9, 50 FPS (both games). USA: Widescreen 16:9, 60 FPS (No Interlacing from the online database).
