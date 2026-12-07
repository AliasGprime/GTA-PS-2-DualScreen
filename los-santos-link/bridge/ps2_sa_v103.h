// GTA San Andreas PS2, USA v1.03 (SLUS_209.46): the EE RAM addresses and structure offsets the
// SA Companion bridge reads and writes. Found by static analysis of the executable (tools/mips.py),
// matched against the PC decompilation's structures; see los-santos-link/addresses-SLUS-20946-v1.03.md for
// how each one was found. Only valid for this exact executable.
//
// Every address is an EE virtual address in the 32 MB main RAM (0x00000000-0x01FFFFFF); the
// emulator reads it as eeMem->Main[addr & 0x01FFFFFF]. Pointers stored in the game (pools, the
// player's ped, the wanted record) are EE addresses too.
#pragma once
#include <stdint.h>

namespace ps2sa {

constexpr uint32_t GP = 0x0066B0F0;  // the program's $gp (crt0), for reference

// ---- functions (for reference / future hooks) ----
constexpr uint32_t FN_FIND_PLAYER_PED = 0x00264040;      // CPed *FindPlayerPed(int id = -1)
constexpr uint32_t FN_FIND_PLAYER_COORS = 0x00263C90;    // CVector FindPlayerCoors(int id)
constexpr uint32_t FN_FIND_PLAYER_VEHICLE = 0x00263DE0;  // CVehicle *FindPlayerVehicle(int id, bool remote)
constexpr uint32_t FN_FIND_PLAYER_SPEED = 0x00263D70;    // CVector &FindPlayerSpeed(int id)
constexpr uint32_t FN_FIND_PLAYER_WANTED = 0x00264080;   // CWanted *FindPlayerWanted(int id)
constexpr uint32_t FN_STATS_GET_VALUE = 0x002D2980;      // float CStats::GetStatValue(uint16)
constexpr uint32_t FN_WEATHER_FORCE = 0x002BDE40;        // CWeather::ForceWeather(int16)
constexpr uint32_t FN_WEATHER_FORCE_NOW = 0x002BDE50;    // CWeather::ForceWeatherNow(int16)
constexpr uint32_t FN_ZONES_GET_ZONE_INFO = 0x002944B0;  // CZoneInfo *CTheZones::GetZoneInfo(CVector *, CZone **)
constexpr uint32_t FN_RADAR_SET_COORD_BLIP = 0x0026B190; // CRadar::SetCoordBlip
constexpr uint32_t FN_RADAR_SET_BLIP_SPRITE = 0x0026C240;// CRadar::SetBlipSprite
constexpr uint32_t FN_RADAR_CLEAR_ACTUAL_BLIP = 0x0026B780;
constexpr uint32_t FN_POOLS_INITIALISE = 0x00265E50;
constexpr uint32_t FN_HUD_DRAW_PLAYER_INFO = 0x002AB300; // money "$%08d", clock "%02d:%02d"
constexpr uint32_t FN_GANGWARS_START_OFFENSIVE = 0x0051DE60;
constexpr uint32_t FN_GANGWARS_START_DEFENSIVE = 0x0051E140;
constexpr uint32_t FN_GANGWARS_SET_ACTIVE = 0x0051E3E0;

// ---- CWorld ----
constexpr uint32_t WORLD_PLAYERS = 0x007095D0;          // CPlayerInfo CWorld::Players[]
constexpr uint32_t PLAYER_INFO_SIZE = 0x1BC;            // PC: 0x190
constexpr uint32_t WORLD_PLAYER_IN_FOCUS = 0x0066BA74;  // uint8 CWorld::PlayerInFocus

// CPlayerInfo
constexpr uint32_t PI_PED = 0x000;            // CPlayerPed *
constexpr uint32_t PI_WANTED = 0x004;         // CWanted * (m_PlayerData.m_Wanted)
constexpr uint32_t PI_REMOTE_VEHICLE = 0x0AC; // CVehicle * (remote-controlled car)
constexpr uint32_t PI_MONEY = 0x0E4;          // int32 m_nMoney
constexpr uint32_t PI_DISPLAY_MONEY = 0x0E8;  // int32 m_nDisplayMoney (what the HUD shows)

// CWanted
constexpr uint32_t WANTED_FLAGS = 0x01E;  // uint8
constexpr uint32_t WANTED_LEVEL = 0x02C;  // int32 m_nWantedLevel (0..6)

// ---- CEntity / CPlaceable (same as PC) ----
constexpr uint32_t ENT_PLACEMENT_POS = 0x004;  // CVector, used when there is no matrix
constexpr uint32_t ENT_PLACEMENT_HEADING = 0x010;
constexpr uint32_t ENT_MATRIX = 0x014;         // CMatrix * (EE address) or 0
constexpr uint32_t MATRIX_RIGHT = 0x000;       // CVector right (heading = atan2(-right.y?...) see bridge)
constexpr uint32_t MATRIX_FORWARD = 0x010;     // CVector forward ("up" in RW terms)
constexpr uint32_t MATRIX_POS = 0x030;         // CVector position
constexpr uint32_t ENT_MODEL_INDEX = 0x022;    // int16
constexpr uint32_t ENT_TYPE_STATUS = 0x036;    // uint8: type (low 3 bits), status (high 5)
constexpr uint32_t PHYS_MOVE_SPEED = 0x044;    // CVector

// ---- CPed (PC offsets + 0x38 up to the player data, + 0x40 from the health on) ----
constexpr uint32_t PED_FLAGS_IN_VEHICLE = 0x4A5;  // uint8, bit 0 = bInVehicle (PC 0x46D)
constexpr uint32_t PED_INTELLIGENCE = 0x4B4;      // CPedIntelligence * (PC 0x47C)
constexpr uint32_t PED_PLAYER_DATA = 0x4B8;       // CPlayerPedData * (PC 0x480)
constexpr uint32_t PED_HEALTH = 0x580;            // float (PC 0x540)
constexpr uint32_t PED_MAX_HEALTH = 0x584;        // float
constexpr uint32_t PED_ARMOUR = 0x588;            // float (PC 0x548)
constexpr uint32_t PED_HEADING = 0x598;           // float m_fCurrentRotation, radians (PC 0x558)
constexpr uint32_t PED_VEHICLE = 0x5CC;           // CVehicle * m_pMyVehicle (PC 0x58C)
constexpr uint32_t PED_TYPE = 0x5D8;              // int32 m_nPedType (PC 0x598)
constexpr uint32_t PED_WEAPONS = 0x5E0;           // CWeapon[13] (PC 0x5A0)
constexpr uint32_t WEAPON_SIZE = 0x1C;            // as PC
constexpr uint32_t WEAPON_TYPE = 0x00;            // int32
constexpr uint32_t WEAPON_AMMO_IN_CLIP = 0x08;    // int32 (PC layout, unverified)
constexpr uint32_t WEAPON_AMMO_TOTAL = 0x0C;      // int32 (PC layout, unverified)
constexpr uint32_t PED_ACTIVE_WEAPON_SLOT = 0x758;// int8 (PC 0x718)

// ---- pools (pointers to CPool; same CPool header as PC) ----
constexpr uint32_t POOL_PEDS = 0x0066B918;      // CPool<CPed> *, 74 slots
constexpr uint32_t POOL_VEHICLES = 0x0066B91C;  // CPool<CVehicle> *, 70 slots
constexpr uint32_t POOL_BUILDINGS = 0x0066B920;
constexpr uint32_t POOL_OBJECTS = 0x0066B924;   // CPool<CObject> *, 250 slots
constexpr uint32_t POOL_DUMMIES = 0x0066B928;
constexpr uint32_t POOL_OBJECTS_FIELD = 0x0;    // T * m_pObjects
constexpr uint32_t POOL_BYTEMAP = 0x4;          // uint8 * m_byteMap (bit 7 = free, low 7 = id)
constexpr uint32_t POOL_SIZE = 0x8;             // int32
constexpr uint32_t PED_SIZE = 0x810;            // pool element sizes
constexpr uint32_t VEHICLE_SIZE = 0xA80;
constexpr uint32_t OBJECT_SIZE = 0x19C;

// ---- CClock ----
constexpr uint32_t CLOCK_HOURS = 0x0066B7AC;    // uint8 ms_nGameClockHours
constexpr uint32_t CLOCK_MINUTES = 0x0066B7B0;  // uint8 ms_nGameClockMinutes

// ---- CWeather ----
constexpr uint32_t WEATHER_OLD = 0x0066BD24;     // int16 OldWeatherType
constexpr uint32_t WEATHER_NEW = 0x0066BD28;     // int16 NewWeatherType
constexpr uint32_t WEATHER_FORCED = 0x0066BD2C;  // int16 ForcedWeatherType (-1 = none)

// ---- CStats ----
constexpr uint32_t STATS_FLOAT = 0x00802160;  // float StatTypesFloat[82], ids 0..81
constexpr uint32_t STATS_INT = 0x008022B0;    // int32 StatTypesInt[], ids 120.. (index id - 120)
constexpr uint32_t STATS_FIRST_INT = 120;

// ---- CRadar ----
constexpr uint32_t RADAR_TRACES = 0x00701F00;  // sRadarTrace ms_RadarTrace[175], PC layout
constexpr uint32_t RADAR_TRACE_COUNT = 175;
constexpr uint32_t RADAR_TRACE_SIZE = 0x28;
// sRadarTrace (as PC): +0x00 colour, +0x04 entity handle, +0x08 CVector pos, +0x14 uint16 counter,
// +0x18 float marker scale, +0x1C uint16 blip scale, +0x20 entry-exit *, +0x24 uint8 sprite,
// +0x25 flags (bright, tracking, short range, friendly, remain, fade), +0x26 display flag:2 | type:4

// ---- CTheZones ----
constexpr uint32_t ZONES_NAV = 0x007B7800;        // CZone NavigationZoneArray[380], 0x20 each (PC layout)
constexpr uint32_t ZONES_NAV_COUNT = 0x0066BB24;  // uint16 TotalNumberOfNavigationZones
constexpr uint32_t ZONES_MAP = 0x007BC130;        // CZone MapZoneArray[], 0x20 each
constexpr uint32_t ZONES_MAP_COUNT = 0x0066BB30;  // uint16
constexpr uint32_t ZONES_INFO = 0x007BA7F0;       // CZoneInfo ZoneInfoArray[], 0x11 each (gang strengths first)
constexpr uint32_t ZONE_SIZE = 0x20;
constexpr uint32_t ZONE_INFO_SIZE = 0x11;
// CZone: +0x00 InfoLabel[8], +0x08 TextLabel[8], +0x10 int16 x1,y1,z1,x2,y2,z2, +0x1C uint16 ZoneInfoIndex,
// +0x1E uint8 type, +0x1F uint8 level

// ---- CGangWars ----
constexpr uint32_t GW_ACTIVE = 0x0066C7F4;            // uint8 bGangWarsActive
constexpr uint32_t GW_STATE = 0x0066C7C8;             // int32 State
constexpr uint32_t GW_STATE2 = 0x0066C7E0;            // int32 State2
constexpr uint32_t GW_GANG1 = 0x0066C7B4;             // int32 Gang1
constexpr uint32_t GW_GANG2 = 0x0066C7DC;             // int32 Gang2
constexpr uint32_t GW_ZONE_INFO = 0x0066C7AC;         // CZoneInfo * pZoneInfoToFightOver
constexpr uint32_t GW_ZONE = 0x0066C7B0;              // CZone * pZoneToFightOver
constexpr uint32_t GW_DIFFICULTY = 0x0066C7C0;        // float
constexpr uint32_t GW_RADAR_BLIP = 0x0066C7EC;        // int32
constexpr uint32_t GW_POINT_OF_ATTACK = 0x0086AB08;   // CVector
constexpr uint32_t GW_PLAYER_START = 0x0086AAF8;      // CVector CoorsOfPlayerAtStartOfWar

}  // namespace ps2sa
