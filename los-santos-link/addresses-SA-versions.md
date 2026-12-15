# GTA San Andreas PS2: the bridge's addresses in every version

The bridge (`pcsx2/SACompanion.cpp`) was written for **USA v1.03** (SLUS-20946, ELF CRC 399A49CA); see
[addresses-SLUS-20946-v1.03.md](addresses-SLUS-20946-v1.03.md) for how each address was found. The other versions
it knows:

| Version | Serial | ELF CRC | gp |
|---|---|---|---|
| USA v1.03 | SLUS-20946 | 399A49CA | 0x0066B0F0 |
| Europe v1.03 (En, Fr, De, Es, It) | SLES-52541 | A1B3F232 | 0x0066B1F0 |
| Europe v2.01 (En, Fr, De, Es, It) | SLES-52541 | B440A8FE | 0x0066B970 |
| USA v3.00 | SLUS-20946 | 2C6BE434 | 0x0066B870 |

## How they were found

The four builds come from the same source: the code is the same, shifted by a few instructions, and the global data
moves by a fixed amount per area. For each address v1.03's code uses, every instruction pair that builds it
(`lui` + `addiu` / load / store, or a `gp`-relative access) was taken with the 20 instructions around it, immediates
masked out. That sequence was looked for in the other build; where it appears exactly once, the same instruction pair
there gives the address. Each address is used in 1 to 40 places, and all of them agree in every build.

The structures did not move: the offsets the bridge reads (player info, ped, weapons, vehicle, wanted level, radar
trace, zones, radio) appear in loads and stores as often in every build (for example `+0x580`, the ped's health,
112 times in each).

The signature the bridge checks (four code words: `FindPlayerPed`, `ForceWeatherNow`, `GetStatValue`) is the same
words, a few bytes further.

## The addresses

| Name | USA v1.03 | Europe v1.03 | Europe v2.01 | USA v3.00 |
|---|---|---|---|---|
| `WORLD_PLAYERS` | 0x007095D0 | 0x007096D0 | 0x0070A260 | 0x0070A160 |
| `WORLD_PLAYER_IN_FOCUS` | 0x0066BA74 | 0x0066BB74 | 0x0066C2F4 | 0x0066C1F4 |
| `POOL_PEDS` | 0x0066B918 | 0x0066BA18 | 0x0066C198 | 0x0066C098 |
| `POOL_VEHICLES` | 0x0066B91C | 0x0066BA1C | 0x0066C19C | 0x0066C09C |
| `POOL_OBJECTS` | 0x0066B924 | 0x0066BA24 | 0x0066C1A4 | 0x0066C0A4 |
| `CLOCK_HOURS` | 0x0066B7AC | 0x0066B8AC | 0x0066C02C | 0x0066BF2C |
| `CLOCK_MINUTES` | 0x0066B7B0 | 0x0066B8B0 | 0x0066C030 | 0x0066BF30 |
| `CLOCK_DAY` | 0x0066B7B8 | 0x0066B8B8 | 0x0066C038 | 0x0066BF38 |
| `WEATHER_OLD` | 0x0066BD24 | 0x0066BE24 | 0x0066C5A4 | 0x0066C4A4 |
| `WEATHER_NEW` | 0x0066BD28 | 0x0066BE28 | 0x0066C5A8 | 0x0066C4A8 |
| `WEATHER_FORCED` | 0x0066BD2C | 0x0066BE2C | 0x0066C5AC | 0x0066C4AC |
| `STATS_FLOAT` | 0x00802160 | 0x00802260 | 0x00802DF0 | 0x00802CF0 |
| `STATS_INT` | 0x008022B0 | 0x008023B0 | 0x00802F40 | 0x00802E40 |
| `RADAR_TRACES` | 0x00701F00 | 0x00702000 | 0x00702B80 | 0x00702A80 |
| `ZONES_NAV` | 0x007B7800 | 0x007B7900 | 0x007B8490 | 0x007B8390 |
| `ZONES_NAV_COUNT` | 0x0066BB24 | 0x0066BC24 | 0x0066C3A4 | 0x0066C2A4 |
| `ZONES_INFO` | 0x007BA7F0 | 0x007BA8F0 | 0x007BB480 | 0x007BB380 |
| `GW_ACTIVE` | 0x0066C7A4 | 0x0066C8A4 | 0x0066D024 | 0x0066CF24 |
| `LOADING_SCREEN_ACTIVE` | 0x0066CA9C | 0x0066CB9C | 0x0066D31C | 0x0066D21C |
| `LOADING_SCREEN_STOPPING` | 0x0066CAD8 | 0x0066CBD8 | 0x0066D358 | 0x0066D258 |
| `LOADING_SCREEN_DONE` | 0x0066CADC | 0x0066CBDC | 0x0066D35C | 0x0066D25C |
| `GW_STATE` | 0x0066C7C8 | 0x0066C8C8 | 0x0066D048 | 0x0066CF48 |
| `GW_GANG1` | 0x0066C7B4 | 0x0066C8B4 | 0x0066D034 | 0x0066CF34 |
| `GW_GANG2` | 0x0066C7DC | 0x0066C8DC | 0x0066D05C | 0x0066CF5C |
| `GW_ZONE` | 0x0066C7B0 | 0x0066C8B0 | 0x0066D030 | 0x0066CF30 |
| `GW_POINT_OF_ATTACK` | 0x0086AB08 | 0x0086AC08 | 0x0086B788 | 0x0086B688 |
| `GW_PLAYER_START` | 0x0086AAF8 | 0x0086ABF8 | 0x0086B778 | 0x0086B678 |
| `MENU_HUD_ON` | 0x006FF965 | 0x006FFA65 | 0x007005C5 | 0x007004C5 |
| `MENU_RADAR_MODE` | 0x006FF968 | 0x006FFA68 | 0x007005C8 | 0x007004C8 |
| `RADIO` | 0x00881940 | 0x00881A40 | 0x008825C0 | 0x008824C0 |
| signature (`FindPlayerPed`'s `bgez a0`) | 0x00264040 | 0x00264130 | 0x00264190 | 0x002640A0 |

## Patches

The patch database names them per version: the European versions have **50 FPS** (they run at 50 Hz) and no
Silentpatch nor subtitle outlines; USA v3.00 has Silentpatch but no outlines. The launcher's lists follow
(`GtaGames.kt`, `otherVersions`).
