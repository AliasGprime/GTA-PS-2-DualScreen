// SPDX-FileCopyrightText: 2026 ARMSX2 contributors
// SPDX-License-Identifier: GPL-3.0+

// SA Companion bridge for GTA San Andreas PS2: USA v1.03 and v3.00 (SLUS-20946), Europe v1.03 and v2.01 (SLES-52541).
//
// SA Companion (https://github.com/Gamersmood/SA-Companion) is a PDA app for the second screen of dual-screen
// handhelds (AYN Thor ...). It talks to the game through small files in a shared folder, /storage/emulated/0/PDA/
// (the app's PROTECTED mode). This file is the game side, done from the emulator: once a frame it reads the PS2's
// main RAM where the game keeps the player, the radar, the zones and the gang wars, and writes the same files the
// GTA SA PC-decompilation port writes (port/linux/platform/companion_bridge.cpp there), so the app needs no change.
//
// Game -> app:
//   state.bin    75 int32: "PDA1", seq, player data (FillState), seq again      20x a second
//   blips.bin    the map markers at a fixed position                             10x a second
//   movers.bin   the markers that follow a car / person / object                 5x a second
//   gangs.bin    72 x 72 grid of who owns which turf                             one row per update
//   gangwar.bin  the gang war in progress, if any                                2x a second
// App -> game:
//   pda_in.bin   commands (weapon, radio, health, wanted level, weather, hour, detonator ...), the waypoint, a cheat code
//   hud.bin      hides the game's own HUD and radar (its Display settings) while the app shows them
//
// The addresses were found by static analysis of SLUS_209.46 v1.03 (see the project's
// docs/addresses-SLUS-20946-v1.03.md), then moved to the other versions (VERSIONS). Nothing runs unless one of these
// executables is in memory (its serial and four code words are checked) and the shared folder exists, so every other
// game, and a player without the app, see no change at all.
//
// Cheats: on the PS2 the codes are button sequences, not typed words. The app sends the PC word (HESOYAM ...); the
// bridge looks it up in a table (built in, and overridable by PDA/ps2_cheats.txt) and presses the buttons on pad 1.

#include "SACompanion.h"

#include "Memory.h"
#include "SIO/Pad/Pad.h"
#include "SIO/Pad/PadDualshock2.h"
#include "VMManager.h"
#include "Host.h"

#include "common/Console.h"

#include <algorithm>
#include <atomic>
#include <cctype>
#include <cmath>
#include <cstdarg>
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <ctime>
#include <deque>
#include <string>
#include <unordered_map>
#include <vector>

#include <sys/stat.h>
#include <unistd.h>

#if defined(__ANDROID__)
#define PDA_DIR "/storage/emulated/0/PDA/"
#else
#define PDA_DIR "PDA/"
#endif

namespace SACompanion
{
namespace
{
// ---- the game (GTA San Andreas PS2): the addresses below are USA v1.03's; another version's are set when it is
// detected (VERSIONS, after the signature) ----

u32 WORLD_PLAYERS = 0x007095D0;
constexpr u32 PLAYER_INFO_SIZE = 0x1BC;
u32 WORLD_PLAYER_IN_FOCUS = 0x0066BA74;
constexpr u32 PI_PED = 0x000;
constexpr u32 PI_WANTED = 0x004;
constexpr u32 PI_MONEY = 0x0E4;

constexpr u32 WANTED_OFF_POINTS = 0x000;
constexpr u32 WANTED_STARS = 0x02C;

constexpr u32 ENT_PLACEMENT_POS = 0x004;
constexpr u32 ENT_PLACEMENT_HEADING = 0x010;
constexpr u32 ENT_MATRIX = 0x014;
constexpr u32 ENT_MODEL_INDEX = 0x022;
constexpr u32 MATRIX_FORWARD = 0x010;
constexpr u32 MATRIX_POS = 0x030;

constexpr u32 PED_FLAGS_IN_VEHICLE = 0x4A5;
constexpr u32 PED_PLAYER_DATA = 0x4B8;
constexpr u32 PED_HEALTH = 0x580;
constexpr u32 PED_ARMOUR = 0x588;
constexpr u32 PED_VEHICLE = 0x5CC;
constexpr u32 PED_TYPE = 0x5D8;
constexpr u32 PED_WEAPONS = 0x5E0;
constexpr u32 WEAPON_SIZE = 0x1C;
constexpr u32 WEAPON_TYPE = 0x00;
constexpr u32 WEAPON_AMMO_IN_CLIP = 0x08;
constexpr u32 WEAPON_AMMO_TOTAL = 0x0C;
constexpr u32 PED_ACTIVE_WEAPON_SLOT = 0x758;
// CPlayerPedData::m_nChosenWeapon (s8, as the PC): the player ped switches to this slot itself each frame
// (CPlayerPed::ProcessWeaponSwitch, 0x1A3318: "chosen = current + 1"), so writing the active slot alone is undone
constexpr u32 PLAYER_DATA_CHOSEN_WEAPON = 0x020;
constexpr int NUM_WEAPON_SLOTS = 13;

u32 POOL_PEDS = 0x0066B918;
u32 POOL_VEHICLES = 0x0066B91C;
u32 POOL_OBJECTS = 0x0066B924;
constexpr u32 PED_SIZE = 0x810;
constexpr u32 VEHICLE_SIZE = 0xA80;
constexpr u32 OBJECT_SIZE = 0x19C;

u32 CLOCK_HOURS = 0x0066B7AC;
u32 CLOCK_MINUTES = 0x0066B7B0;
u32 CLOCK_DAY = 0x0066B7B8;

u32 WEATHER_OLD = 0x0066BD24;
u32 WEATHER_NEW = 0x0066BD28;
u32 WEATHER_FORCED = 0x0066BD2C;

u32 STATS_FLOAT = 0x00802160;
u32 STATS_INT = 0x008022B0;
constexpr int STATS_FIRST_INT = 120;
constexpr int STATS_MAX_FLOAT = 82;

u32 RADAR_TRACES = 0x00701F00;
constexpr int RADAR_TRACE_COUNT = 175;
constexpr u32 RADAR_TRACE_SIZE = 0x28;

u32 ZONES_NAV = 0x007B7800;
u32 ZONES_NAV_COUNT = 0x0066BB24;
u32 ZONES_INFO = 0x007BA7F0;
constexpr u32 ZONE_SIZE = 0x20;
constexpr u32 ZONE_INFO_SIZE = 0x11;
constexpr int MAX_NAV_ZONES = 380;

// CGangWars::bGangWarsActive: written only by SetGangWarsActive (0x522010, the script command) and cleared at the
// start of a game; the map's turf drawing reads it. Not 0x66C7F4, which Update (0x51E3E0) sets each frame from
// IsPlayerOnAMission() and so goes on during a phone call.
u32 GW_ACTIVE = 0x0066C7A4;
// CLoadingScreen::m_bActive: 1 from CLoadingScreen::Init (0x592430, which loads loadscs.txd) to Shutdown (0x5925D0).
u32 LOADING_SCREEN_ACTIVE = 0x0066CA9C;
u32 LOADING_SCREEN_STOPPING = 0x0066CAD8; // set by CLoadingScreen::Shutdown
u32 LOADING_SCREEN_DONE = 0x0066CADC; // set when the loading thread has drawn its last frame
u32 GW_STATE = 0x0066C7C8;
u32 GW_GANG1 = 0x0066C7B4;
u32 GW_GANG2 = 0x0066C7DC;
u32 GW_ZONE = 0x0066C7B0;
u32 GW_POINT_OF_ATTACK = 0x0086AB08;
u32 GW_PLAYER_START = 0x0086AAF8;

// FrontEndMenuManager (CMenuManager, 0x6FF940): the Display menu's settings. Its option handler (0x23B3A0)
// flips +0x25 for "HUD"; CHud::Draw (0x2AFFA0) draws the player info only when it and CTheScripts::bDisplayHud
// are set, and the radar (0x2AC760) returns at once when the radar mode is 2.
u32 MENU_HUD_ON = 0x006FF965;     // u8
u32 MENU_RADAR_MODE = 0x006FF968; // s32: 0 map and blips, 1 blips only, 2 off
constexpr s32 RADAR_MODE_OFF = 2;

// AERadioTrackManager (CAERadioTrackManager). RetuneRadio (0x565C50) only stores the station in
// m_nScriptRetuneStationID, which the radio's service (0x5671E8) applies and sets back to -1;
// GetCurrentRadioStationID (0x566040) reads m_ActiveSettings.StationID and says RS_OFF for -1.
u32 RADIO = 0x00881940;
constexpr u32 RADIO_SCRIPT_RETUNE = 0x078;  // s32
constexpr u32 RADIO_ACTIVE_STATION = 0x0E1; // s8
constexpr int RS_OFF = 12;                  // no MP3 player on the PS2: police 0, stations 1-11, off 12

// CVehicle::m_nVehicleFlags is at +0x430 (the PC's +0x428 plus 8): bSirenOrAlarm is bit 7 of its 6th byte,
// which the car AI sets after UsesSiren (0x16BBA0: models 407, 416, 423, 432 and the police cars)
constexpr u32 VEH_SIREN_FLAGS = 0x435;
constexpr u8 VEH_SIREN_BIT = 0x80;

constexpr int WEAPONTYPE_DETONATOR = 40;

// code words at known places, the same in every version: FindPlayerPed (bgez a0; lbu a0, PlayerInFocus(gp)),
// ForceWeatherNow (sh a0, ForcedWeatherType(gp)), GetStatValue (andi v0, a0, 0xffff)
struct CodeWord
{
	u32 addr, value;
};

// The versions of the game. The structures are the same in all of them; only the global addresses move, by a
// fixed amount per data area. The other versions' addresses were found from v1.03's by matching the code that
// uses each one (every address in 1 to 40 places, all agreeing): los-santos-link/addresses-SA-versions.md.
u32* const VERSION_ADDRS[] = {
	&WORLD_PLAYERS, &WORLD_PLAYER_IN_FOCUS, &POOL_PEDS, &POOL_VEHICLES, &POOL_OBJECTS,
	&CLOCK_HOURS, &CLOCK_MINUTES, &CLOCK_DAY, &WEATHER_OLD, &WEATHER_NEW,
	&WEATHER_FORCED, &STATS_FLOAT, &STATS_INT, &RADAR_TRACES, &ZONES_NAV,
	&ZONES_NAV_COUNT, &ZONES_INFO, &GW_ACTIVE, &LOADING_SCREEN_ACTIVE, &LOADING_SCREEN_STOPPING,
	&LOADING_SCREEN_DONE, &GW_STATE, &GW_GANG1, &GW_GANG2, &GW_ZONE,
	&GW_POINT_OF_ATTACK, &GW_PLAYER_START, &MENU_HUD_ON, &MENU_RADAR_MODE, &RADIO,
};
constexpr size_t NUM_VERSION_ADDRS = sizeof(VERSION_ADDRS) / sizeof(VERSION_ADDRS[0]);
struct Version
{
	const char* serial;
	const char* name;
	CodeWord signature[4];
	u32 addrs[NUM_VERSION_ADDRS]; // in VERSION_ADDRS' order
};
constexpr Version VERSIONS[] = {
	{"SLUS-20946", "USA v1.03",
		{{0x00264040, 0x04810003}, {0x00264048, 0x93840984}, {0x002BDE50, 0xA7840C3C}, {0x002D2980, 0x3082FFFF}},
		{0x007095D0, 0x0066BA74, 0x0066B918, 0x0066B91C, 0x0066B924, 0x0066B7AC,
		0x0066B7B0, 0x0066B7B8, 0x0066BD24, 0x0066BD28, 0x0066BD2C, 0x00802160,
		0x008022B0, 0x00701F00, 0x007B7800, 0x0066BB24, 0x007BA7F0, 0x0066C7A4,
		0x0066CA9C, 0x0066CAD8, 0x0066CADC, 0x0066C7C8, 0x0066C7B4, 0x0066C7DC,
		0x0066C7B0, 0x0086AB08, 0x0086AAF8, 0x006FF965, 0x006FF968, 0x00881940}},
	{"SLES-52541", "Europe v1.03",
		{{0x00264130, 0x04810003}, {0x00264138, 0x93840984}, {0x002BDF40, 0xA7840C3C}, {0x002D2A70, 0x3082FFFF}},
		{0x007096D0, 0x0066BB74, 0x0066BA18, 0x0066BA1C, 0x0066BA24, 0x0066B8AC,
		0x0066B8B0, 0x0066B8B8, 0x0066BE24, 0x0066BE28, 0x0066BE2C, 0x00802260,
		0x008023B0, 0x00702000, 0x007B7900, 0x0066BC24, 0x007BA8F0, 0x0066C8A4,
		0x0066CB9C, 0x0066CBD8, 0x0066CBDC, 0x0066C8C8, 0x0066C8B4, 0x0066C8DC,
		0x0066C8B0, 0x0086AC08, 0x0086ABF8, 0x006FFA65, 0x006FFA68, 0x00881A40}},
	{"SLES-52541", "Europe v2.01",
		{{0x00264190, 0x04810003}, {0x00264198, 0x93840984}, {0x002BE050, 0xA7840C3C}, {0x002D2BA0, 0x3082FFFF}},
		{0x0070A260, 0x0066C2F4, 0x0066C198, 0x0066C19C, 0x0066C1A4, 0x0066C02C,
		0x0066C030, 0x0066C038, 0x0066C5A4, 0x0066C5A8, 0x0066C5AC, 0x00802DF0,
		0x00802F40, 0x00702B80, 0x007B8490, 0x0066C3A4, 0x007BB480, 0x0066D024,
		0x0066D31C, 0x0066D358, 0x0066D35C, 0x0066D048, 0x0066D034, 0x0066D05C,
		0x0066D030, 0x0086B788, 0x0086B778, 0x007005C5, 0x007005C8, 0x008825C0}},
	{"SLUS-20946", "USA v3.00",
		{{0x002640A0, 0x04810003}, {0x002640A8, 0x93840984}, {0x002BDF60, 0xA7840C3C}, {0x002D2AB0, 0x3082FFFF}},
		{0x0070A160, 0x0066C1F4, 0x0066C098, 0x0066C09C, 0x0066C0A4, 0x0066BF2C,
		0x0066BF30, 0x0066BF38, 0x0066C4A4, 0x0066C4A8, 0x0066C4AC, 0x00802CF0,
		0x00802E40, 0x00702A80, 0x007B8390, 0x0066C2A4, 0x007BB380, 0x0066CF24,
		0x0066D21C, 0x0066D258, 0x0066D25C, 0x0066CF48, 0x0066CF34, 0x0066CF5C,
		0x0066CF30, 0x0086B688, 0x0086B678, 0x007004C5, 0x007004C8, 0x008824C0}},
};
const Version* s_version = nullptr;
const char* VersionName() { return s_version ? s_version->name : nullptr; }

// sRadarTrace (as the PC's)
constexpr int BLIPTYPE_UNUSED = 0, BLIPTYPE_CAR = 1, BLIPTYPE_CHAR = 2, BLIPTYPE_OBJECT = 3, BLIPTYPE_COORDS = 4,
			  BLIPTYPE_CONTACT = 5, BLIPTYPE_SEARCHLIGHT = 6, BLIPTYPE_PICKUP = 7, BLIPTYPE_AIRSTRIP = 8;
constexpr int BLIPDISPLAY_NEITHER = 0, BLIPDISPLAY_BLIPONLY = 2;
constexpr int RADAR_SPRITE_WAYPOINT = 41;

// ---- the app's files ----
constexpr u32 STATE_MAGIC = 0x31414450u;   // "PDA1"
constexpr u32 INBOX_MAGIC = 0x31494450u;   // "PDI1"
constexpr u32 BLIPS_MAGIC = 0x31424450u;   // "PDB1"
constexpr u32 MOVERS_MAGIC = 0x314D4450u;  // "PDM1"
constexpr u32 GANG_MAGIC = 0x31474450u;    // "PDG1"
constexpr u32 GANGWAR_MAGIC = 0x31564450u; // "PDV1"
constexpr u32 HUD_MAGIC = 0x31484450u;     // "PDH1"

constexpr int STATE_INTS = 75;
constexpr int INBOX_INTS = 17;
constexpr int GANG_COLS = 72;
constexpr int GANG_ROWS = 72;
constexpr int GANG_CELLS = GANG_COLS * GANG_ROWS;
constexpr float GANG_CELL = 6000.0f / GANG_COLS;
constexpr int MAX_LISTED_WEAPONS = 13;

constexpr int CMD_RADIO = 1000;
constexpr int CMD_CHEAT_ARMOUR = 2001;
constexpr int CMD_CHEAT_MONEY = 2002;
constexpr int CMD_HEALTH = 3000;
constexpr int CMD_WANTED = 4000;
constexpr int CMD_WEATHER = 5000;
constexpr int CMD_HOUR = 6000;
constexpr int CMD_DETONATE = 7000;

constexpr u16 STAT_FAT = 21, STAT_STAMINA = 22, STAT_MUSCLE = 23, STAT_MAX_HEALTH = 24, STAT_SEX_APPEAL = 25,
			  STAT_RESPECT = 68, STAT_DRIVING = 160, STAT_FLYING = 223, STAT_LUNG = 225, STAT_BIKE = 229,
			  STAT_CYCLING = 230;

constexpr int WANTED_LEVEL_POINTS[7] = {0, 50 + 20, 180 + 20, 550 + 20, 1200 + 20, 2400 + 20, 4600 + 20};

// ---- state ----
enum class Game
{
	Unknown,
	Yes,
	No,
};
Game s_game = Game::Unknown;
u32 s_crc = 0;
u32 s_frame = 0;
u32 s_lastFolderCheck = 0;
bool s_folderChecked = false;
bool s_enabled = false;
// PDA - Companion switched off in the launcher (file PDA/ps2_pda_off): no data for the PDA, the game keeps its own
// HUD. Read once per game start; -1 = not read yet.
int s_pdaOff = -1;

u32 s_seq = 0;
bool s_inboxSeeded = false;
s32 s_lastCmdSeq = 0, s_lastWpSeq = 0, s_lastCheatSeq = 0;
time_t s_inMtime = 0;
long s_inNsec = 0;
off_t s_inSize = -1;

u8 s_gang[GANG_CELLS];
int s_gangRow = 0;
u32 s_gangSeq = 0;
int s_gangLastHidden = -1;

u32 s_warCounter = 0;
s32 s_warLast[14];
bool s_warWritten = false;

u32 s_moverCounter = 0;
u32 s_blipCounter = 0;
int s_blipPrevCount = -1;
std::vector<s32> s_blipPrev;
int s_hudHide = -1;
int s_waypointSlot = -1;

// buttons still to press for a cheat: (input, frames)
struct PadStep
{
	int input; // PadDualshock2::Inputs, or -1 for a pause
	int frames;
	bool down;
};
std::deque<PadStep> s_padSteps;
int s_padFramesLeft = 0;
std::unordered_map<std::string, std::vector<int>> s_cheats;
bool s_cheatsLoaded = false;

// ---- PS2 memory ----
bool IsRamPtr(u32 p)
{
	p &= 0x1FFFFFFF;
	return p >= 0x00100000 && p < Ps2MemSize::MainRam;
}

template <typename T>
T Rd(u32 addr)
{
	T v{};
	addr &= 0x01FFFFFF;
	if (addr + sizeof(T) <= Ps2MemSize::MainRam)
		std::memcpy(&v, &eeMem->Main[addr], sizeof(T));
	return v;
}

template <typename T>
void Wr(u32 addr, T v)
{
	addr &= 0x01FFFFFF;
	if (addr + sizeof(T) <= Ps2MemSize::MainRam)
		std::memcpy(&eeMem->Main[addr], &v, sizeof(T));
}

u32 Rd32(u32 a) { return Rd<u32>(a); }
float RdF(u32 a) { return Rd<float>(a); }

// ---- View distance (an option of the launcher's Recommended settings; off unless PDA_DIR "sa_view_distance" exists) ----
// The file holds two factors, "far objects": far stretches the time cycle's far clip (CTimeCycle's FarClp, int16
// [8 hours][23 weathers], read from TIMECYCP.DAT); objects stretches the draw distance of the models drawn closer
// than 299 m (CBaseModelInfo +0x18: trees at 150, props), not the buildings' (299 and more: their LODs take over).
// The game's own values are kept and the factors applied to them, so a new factor (or none) puts them back.
// They apply in planes and helicopters only (StepView): on foot or on the jetpack the extra streaming stutters.
struct ViewAddrs
{
	const char* version; // Version::name
	u32 farClip;         // CTimeCycle::m_nFarClip
	u32 modelPtrs;       // CModelInfo::ms_modelInfoPtrs
	u32 modelCount;
	u32 atomicVtable;    // CAtomicModelInfo's: the map's objects
};
constexpr ViewAddrs VIEW_ADDRS[] = {
	{"USA v1.03", 0x00707A60, 0x007A8780, 15064, 0x0065D350},
	// the other versions, matched by the code that uses them (work/versions/port.py, 3/3 sure each)
	{"Europe v1.03", 0x00707B60, 0x007A8880, 15064, 0x0065D450},
	{"Europe v2.01", 0x007086F0, 0x007A9410, 15064, 0x0065DBD0},
	{"USA v3.00", 0x007085F0, 0x007A9310, 15064, 0x0065DAD0},
};
constexpr int FAR_CLIP_COUNT = 8 * 23;
std::vector<s16> s_farOrig;
std::vector<std::pair<u32, float>> s_drawOrig;
float s_viewFar = 1.0f, s_viewObjects = 1.0f;
float s_fileFar = 1.0f, s_fileObjects = 1.0f; // the file's factors, applied while flying
const char* VersionName();
void Log(const char* fmt, ...);

// ---- Jetpack: the PDA's altimeter shows in aircraft and on the jetpack, which is no vehicle but a task ----
// The ped's CPedIntelligence (+0x4B4) starts with its CTaskManager's tasks (5 primary, 6 secondary): on the jetpack
// one of them is CTaskSimpleJetPack (its GetTaskType returns 0x517), found by its vtable.
struct JetpackAddrs
{
	const char* version; // Version::name
	u32 vtable;          // CTaskSimpleJetPack's
};
constexpr JetpackAddrs JETPACK_ADDRS[] = {
	{"USA v1.03", 0x00662280},
	{"Europe v1.03", 0x00662380},
	{"Europe v2.01", 0x00662B00},
	{"USA v3.00", 0x00662A00},
};
constexpr u32 PED_INTELLIGENCE = 0x4B4;

bool OnJetpack(u32 ped)
{
	const char* name = VersionName();
	if (!name)
		return false;
	u32 vtable = 0;
	for (const JetpackAddrs& a : JETPACK_ADDRS)
		if (std::strcmp(a.version, name) == 0)
			vtable = a.vtable;
	const u32 intel = Rd32(ped + PED_INTELLIGENCE);
	if (!vtable || !IsRamPtr(intel))
		return false;
	for (int i = 0; i < 11; i++)
	{
		const u32 task = Rd32(intel + 4 + 4 * i);
		if (IsRamPtr(task) && Rd32(task) == vtable)
			return true;
	}
	return false;
}

void ResetView()
{
	s_farOrig.clear();
	s_drawOrig.clear();
	s_viewFar = s_viewObjects = 1.0f;
	s_fileFar = s_fileObjects = 1.0f;
}

// San Andreas' planes and helicopters (the PDA's AircraftModels): only there do the longer distances apply. Measured on
// the Thor: in the Hydra objects x1.5 cost nothing seen, on the jetpack or on foot they stutter as the city streams.
constexpr s16 AIRCRAFT_MODELS[] = {460, 476, 511, 512, 513, 519, 520, 553, 577, 592, 593,
	417, 425, 447, 469, 487, 488, 497, 548, 563};

bool InAircraft(u32 ped)
{
	if (!(Rd<u8>(ped + PED_FLAGS_IN_VEHICLE) & 1))
		return false;
	const u32 vehicle = Rd32(ped + PED_VEHICLE);
	if (!IsRamPtr(vehicle))
		return false;
	const s16 model = Rd<s16>(vehicle + ENT_MODEL_INDEX);
	for (s16 m : AIRCRAFT_MODELS)
		if (m == model)
			return true;
	return false;
}

void StepView(u32 frame, u32 ped)
{
	// a quarter of a second to follow the player into or out of an aircraft, the file read once a second
	if (frame % 15 != 8 || !VersionName())
		return;
	const ViewAddrs* v = nullptr;
	for (const ViewAddrs& a : VIEW_ADDRS)
		if (std::strcmp(a.version, VersionName()) == 0)
			v = &a;
	if (!v)
		return;
	if (frame % 60 == 23)
	{
		s_fileFar = s_fileObjects = 1.0f;
		if (FILE* f = fopen(PDA_DIR "sa_view_distance", "r"))
		{
			if (std::fscanf(f, "%f %f", &s_fileFar, &s_fileObjects) < 2)
				s_fileObjects = s_fileFar;
			fclose(f);
			s_fileFar = std::clamp(s_fileFar, 1.0f, 3.0f);
			s_fileObjects = std::clamp(s_fileObjects, 1.0f, 4.0f);
		}
	}
	const bool flying = InAircraft(ped);
	const float far = flying ? s_fileFar : 1.0f, objects = flying ? s_fileObjects : 1.0f;
	if (s_farOrig.empty())
	{
		if (far == 1.0f && objects == 1.0f)
			return; // never touched: nothing to keep
		for (int i = 0; i < FAR_CLIP_COUNT; i++)
			s_farOrig.push_back(Rd<s16>(v->farClip + 2 * i));
		for (u32 i = 0; i < v->modelCount; i++)
		{
			const u32 mi = Rd32(v->modelPtrs + 4 * i);
			if (!IsRamPtr(mi) || Rd32(mi) != v->atomicVtable)
				continue;
			const float d = RdF(mi + 0x18);
			if (d > 0.0f && d < 299.0f)
				s_drawOrig.push_back({mi, d});
		}
		Log("view distance: %d far clips, %d models kept", FAR_CLIP_COUNT, (int)s_drawOrig.size());
	}
	if (far == s_viewFar && objects == s_viewObjects)
		return;
	for (int i = 0; i < FAR_CLIP_COUNT; i++)
		if (s_farOrig[i] > 0) // -1: no value for that hour
			Wr<s16>(v->farClip + 2 * i, (s16)std::min(s_farOrig[i] * far, 3000.0f));
	for (const auto& [mi, d] : s_drawOrig)
		Wr<float>(mi + 0x18, d * objects);
	s_viewFar = far;
	s_viewObjects = objects;
	Log("view distance: far clip x%.2f, objects x%.2f", far, objects);
}

struct Vec
{
	float x, y, z;
};

Vec RdVec(u32 a) { return {RdF(a), RdF(a + 4), RdF(a + 8)}; }

s32 FloatBits(float v)
{
	s32 i;
	std::memcpy(&i, &v, 4);
	return i;
}

float BitsFloat(s32 i)
{
	float v;
	std::memcpy(&v, &i, 4);
	return v;
}

Vec EntityPos(u32 e)
{
	u32 m = Rd32(e + ENT_MATRIX);
	return IsRamPtr(m) ? RdVec(m + MATRIX_POS) : RdVec(e + ENT_PLACEMENT_POS);
}

// CPlaceable::GetHeading: radians, anticlockwise from north
float EntityHeading(u32 e)
{
	u32 m = Rd32(e + ENT_MATRIX);
	if (IsRamPtr(m))
		return std::atan2(-RdF(m + MATRIX_FORWARD), RdF(m + MATRIX_FORWARD + 4));
	return RdF(e + ENT_PLACEMENT_HEADING);
}

float StatValue(u16 id)
{
	if (id < STATS_MAX_FLOAT)
		return RdF(STATS_FLOAT + id * 4u);
	if (id >= STATS_FIRST_INT)
		return (float)Rd<s32>(STATS_INT + (id - STATS_FIRST_INT) * 4u);
	return 0.0f;
}

u32 PlayerInfo() { return WORLD_PLAYERS + Rd<u8>(WORLD_PLAYER_IN_FOCUS) * PLAYER_INFO_SIZE; }

u32 PlayerPed()
{
	u32 ped = Rd32(PlayerInfo() + PI_PED);
	return IsRamPtr(ped) ? ped : 0;
}

// CPool<T>::GetAt(handle): the slot's id byte must match the handle's
u32 PoolAt(u32 poolPtrAddr, u32 elemSize, s32 handle)
{
	u32 pool = Rd32(poolPtrAddr);
	if (!IsRamPtr(pool) || handle < 0)
		return 0;
	u32 objects = Rd32(pool), flags = Rd32(pool + 4);
	s32 size = Rd<s32>(pool + 8);
	s32 index = handle >> 8;
	if (!IsRamPtr(objects) || !IsRamPtr(flags) || index >= size)
		return 0;
	if (Rd<u8>(flags + index) != (u8)(handle & 0xFF))
		return 0;
	return objects + (u32)index * elemSize;
}

// ---- zones (CTheZones::FindSmallestZoneForPosition / GetZoneInfo) ----
struct Zone
{
	u8 label[8];
	s16 x1, y1, z1, x2, y2, z2;
	u16 infoIndex;
	u8 type;
};
std::vector<Zone> s_zones;

void LoadZones()
{
	int count = Rd<u16>(ZONES_NAV_COUNT);
	if (count < 0 || count > MAX_NAV_ZONES)
		count = 0;
	s_zones.resize(count);
	for (int i = 0; i < count; i++)
	{
		u32 a = ZONES_NAV + i * ZONE_SIZE;
		Zone& z = s_zones[i];
		std::memcpy(z.label, &eeMem->Main[a], 8);
		z.x1 = Rd<s16>(a + 0x10);
		z.y1 = Rd<s16>(a + 0x12);
		z.z1 = Rd<s16>(a + 0x14);
		z.x2 = Rd<s16>(a + 0x16);
		z.y2 = Rd<s16>(a + 0x18);
		z.z2 = Rd<s16>(a + 0x1A);
		z.infoIndex = Rd<u16>(a + 0x1C);
		z.type = Rd<u8>(a + 0x1E);
	}
}

int SmallestZone(const Vec& p, bool navigationOnly)
{
	if (s_zones.empty())
		return -1;
	int best = 0;
	u32 bestSize = (u32)((s_zones[0].x2 - s_zones[0].x1) + (s_zones[0].y2 - s_zones[0].y1));
	for (size_t i = 1; i < s_zones.size(); i++)
	{
		const Zone& z = s_zones[i];
		if (navigationOnly && z.type != 0)
			continue;
		if (p.x >= z.x1 && p.x <= z.x2 && p.y >= z.y1 && p.y <= z.y2 && p.z >= z.z1 && p.z <= z.z2)
		{
			u32 size = (u32)((z.x2 - z.x1) + (z.y2 - z.y1));
			if (size < bestSize)
			{
				best = (int)i;
				bestSize = size;
			}
		}
	}
	return best;
}

u32 ZoneInfoAt(const Vec& p)
{
	int z = SmallestZone(p, false);
	return ZONES_INFO + (z >= 0 ? s_zones[z].infoIndex : 0) * ZONE_INFO_SIZE;
}

// ---- files ----
void Log(const char* fmt, ...)
{
	char buf[400];
	va_list args;
	va_start(args, fmt);
	std::vsnprintf(buf, sizeof(buf), fmt, args);
	va_end(args);
	Console.WriteLn("SACompanion: %s", buf);
	if (FILE* f = std::fopen(PDA_DIR "pda_log.txt", "a"))
	{
		std::fprintf(f, "[ps2] %s\n", buf);
		std::fclose(f);
	}
}

bool WriteAtomic(const char* name, const void* data, size_t bytes)
{
	char tmp[128], fin[128];
	std::snprintf(tmp, sizeof(tmp), PDA_DIR "%s.tmp", name);
	std::snprintf(fin, sizeof(fin), PDA_DIR "%s.bin", name);
	FILE* f = std::fopen(tmp, "wb");
	if (!f)
		return false;
	size_t wrote = std::fwrite(data, 1, bytes, f);
	std::fclose(f);
	return wrote == bytes && std::rename(tmp, fin) == 0;
}

// ---- blips.bin ----
struct Trace
{
	u32 colour;
	s32 poolIndex;
	Vec pos;
	s8 sprite;
	u8 flags;    // bright, tracking, short range, friendly, remain, fade, appearance:2
	u8 display;  // display flag:2, type:4
	int Type() const { return (display >> 2) & 0xF; }
	int Display() const { return display & 3; }
	bool Tracking() const { return (flags >> 1) & 1; }
};

Trace ReadTrace(int i)
{
	u32 a = RADAR_TRACES + i * RADAR_TRACE_SIZE;
	Trace t;
	t.colour = Rd32(a);
	t.poolIndex = Rd<s32>(a + 4);
	t.pos = RdVec(a + 8);
	t.sprite = Rd<s8>(a + 0x24);
	t.flags = Rd<u8>(a + 0x25);
	t.display = Rd<u8>(a + 0x26);
	return t;
}

void WriteBlips()
{
	std::vector<s32> out(3);
	int count = 0;
	for (int i = 0; i < RADAR_TRACE_COUNT; i++)
	{
		Trace t = ReadTrace(i);
		if (!t.Tracking() || t.Display() == BLIPDISPLAY_NEITHER)
			continue;
		int type = t.Type();
		if (type != BLIPTYPE_COORDS && type != BLIPTYPE_CONTACT && type != BLIPTYPE_PICKUP &&
			type != BLIPTYPE_SEARCHLIGHT && type != BLIPTYPE_AIRSTRIP)
			continue;
		if (!(t.pos.x > -4000.0f && t.pos.x < 4000.0f && t.pos.y > -4000.0f && t.pos.y < 4000.0f))
			continue;
		out.push_back((u8)t.sprite);
		out.push_back((s32)t.colour);
		out.push_back(type);
		out.push_back(FloatBits(t.pos.x));
		out.push_back(FloatBits(t.pos.y));
		count++;
	}
	std::vector<s32> body(out.begin() + 3, out.end());
	if (count == s_blipPrevCount && body == s_blipPrev)
		return;
	s_blipPrevCount = count;
	s_blipPrev = body;
	out[0] = (s32)BLIPS_MAGIC;
	out[1] = (s32)++s_blipCounter;
	out[2] = count;
	WriteAtomic("blips", out.data(), out.size() * sizeof(s32));
}

// ---- hud.bin, restart.flag ----
// The game has no "HUD hidden for now" switch, only the player's Display settings, which it saves with the
// game's settings. So the player's own values are kept in a file while the app hides the HUD: if the game
// saves its settings meanwhile (or the emulator is closed), the next show still puts them back.
#define HUD_SAVED_FILE PDA_DIR "ps2_hud_saved.bin"

void ApplyHud(bool hide)
{
	s32 saved[2];
	bool haveSaved = false;
	if (FILE* f = std::fopen(HUD_SAVED_FILE, "rb"))
	{
		haveSaved = std::fread(saved, sizeof(s32), 2, f) == 2;
		std::fclose(f);
	}
	if (hide)
	{
		if (!haveSaved)
		{
			saved[0] = Rd<u8>(MENU_HUD_ON);
			saved[1] = Rd<s32>(MENU_RADAR_MODE);
			if (FILE* f = std::fopen(HUD_SAVED_FILE, "wb"))
			{
				std::fwrite(saved, sizeof(s32), 2, f);
				std::fclose(f);
			}
			Log("player's HUD settings kept (HUD %d, radar mode %d)", saved[0], saved[1]);
		}
		// again every time: the game reloads its settings from the memory card, and the menu can change them
		Wr<u8>(MENU_HUD_ON, 0);
		Wr<s32>(MENU_RADAR_MODE, RADAR_MODE_OFF);
	}
	else if (haveSaved)
	{
		Wr<u8>(MENU_HUD_ON, (u8)(saved[0] ? 1 : 0));
		Wr<s32>(MENU_RADAR_MODE, (saved[1] >= 0 && saved[1] <= RADAR_MODE_OFF) ? saved[1] : 0);
		unlink(HUD_SAVED_FILE);
		Log("player's HUD settings put back (HUD %d, radar mode %d)", saved[0], saved[1]);
	}
}

void ReadHud()
{
	int hide = 0;
	if (FILE* f = std::fopen(PDA_DIR "hud.bin", "rb"))
	{
		s32 v[3] = {0, 1, 100};
		size_t n = std::fread(v, sizeof(s32), 3, f);
		std::fclose(f);
		if (n >= 2 && (u32)v[0] == HUD_MAGIC)
			hide = v[1] == 0;
	}
	if (hide != s_hudHide)
	{
		s_hudHide = hide;
		Log("game HUD and radar %s", hide ? "hidden (the app shows them)" : "shown");
	}
	ApplyHud(hide != 0);
}

void CheckRestartFlag()
{
	if (access(PDA_DIR "restart.flag", F_OK) != 0)
		return;
	unlink(PDA_DIR "restart.flag");
	Log("restart.flag found: the app asked for a restart; restart the game from the emulator to apply it");
}

// ---- state.bin ----
void FillState(s32* s, u32 ped)
{
	std::memset(s, 0, STATE_INTS * sizeof(s32));

	bool inVehicle = Rd<u8>(ped + PED_FLAGS_IN_VEHICLE) & 1;
	u32 vehicle = inVehicle ? Rd32(ped + PED_VEHICLE) : 0;
	if (!IsRamPtr(vehicle))
		vehicle = 0;
	Vec pos = EntityPos(ped);
	s[2] = FloatBits(pos.x);
	s[3] = FloatBits(pos.y);
	s[4] = FloatBits(pos.z);

	float heading = EntityHeading(vehicle ? vehicle : ped) * 180.0f / 3.14159265f;
	if (heading < 0.0f)
		heading += 360.0f;
	s[5] = FloatBits(360.0f - heading);

	s[6] = (s32)RdF(ped + PED_HEALTH);
	s[7] = (s32)RdF(ped + PED_ARMOUR);
	s[8] = Rd<s32>(PlayerInfo() + PI_MONEY);
	u32 wanted = Rd32(PlayerInfo() + PI_WANTED);
	s[9] = IsRamPtr(wanted) ? Rd<s32>(wanted + WANTED_STARS) : 0;
	s8 slot = Rd<s8>(ped + PED_ACTIVE_WEAPON_SLOT);
	if (slot >= 0 && slot < NUM_WEAPON_SLOTS)
		s[10] = Rd<s32>(ped + PED_WEAPONS + slot * WEAPON_SIZE + WEAPON_TYPE);
	s[11] = vehicle ? 1 : 0;
	s[12] = Rd<u8>(CLOCK_HOURS);
	s[13] = Rd<u8>(CLOCK_MINUTES);
	int day = (int)Rd<u8>(CLOCK_DAY) - 1;
	s[14] = (day < 0 || day > 6) ? 0 : day;

	s[15] = FloatBits(StatValue(STAT_RESPECT) * 0.1f);
	s[16] = FloatBits(StatValue(STAT_SEX_APPEAL) * 0.1f);
	s[17] = FloatBits(StatValue(STAT_MUSCLE) * 0.1f);
	s[18] = FloatBits(StatValue(STAT_FAT) * 0.1f);
	s[19] = FloatBits(StatValue(STAT_STAMINA) * 0.1f);
	s[20] = FloatBits(StatValue(STAT_LUNG) * 0.1f);

	int listed = 0;
	for (int w = 0; w < NUM_WEAPON_SLOTS && listed < MAX_LISTED_WEAPONS; w++)
	{
		u32 a = ped + PED_WEAPONS + w * WEAPON_SIZE;
		s32 type = Rd<s32>(a + WEAPON_TYPE);
		if (type <= 0 || type > 60)
			continue;
		s32 total = Rd<s32>(a + WEAPON_AMMO_TOTAL), clip = Rd<s32>(a + WEAPON_AMMO_IN_CLIP);
		s32* e = &s[22 + listed * 3];
		e[0] = type;
		e[1] = total > 0 ? total : 0;
		e[2] = clip >= 0 ? clip : -1;
		listed++;
	}
	s[21] = listed;

	int zone = SmallestZone(pos, true);
	if (zone >= 0)
		std::memcpy(&s[61], s_zones[zone].label, 8);
	if (Rd<u8>(GW_ACTIVE))
	{
		u32 info = ZoneInfoAt(pos);
		for (int g = 0; g < 4; g++)
			s[63 + g] = Rd<u8>(info + g * 2) | (Rd<u8>(info + g * 2 + 1) << 16);
	}

	s[67] = FloatBits(StatValue(STAT_MAX_HEALTH));
	if (vehicle)
		s[68] = (u16)Rd<s16>(vehicle + ENT_MODEL_INDEX) | ((Rd<u8>(vehicle + VEH_SIREN_FLAGS) & VEH_SIREN_BIT) ? 0x10000 : 0);
	else if (OnJetpack(ped))
		s[68] = 0x20000; // bit 17: on foot, on the jetpack (the PDA's altimeter)
	// the script's channel numbers, as the PC game's GetCurrentRadioStationID() - 1, whose 12 is off
	s8 station = Rd<s8>(RADIO + RADIO_ACTIVE_STATION);
	s[69] = (station < 0 || station >= RS_OFF) ? 12 : station - 1;

	s[70] = FloatBits(StatValue(STAT_DRIVING) * 0.1f);
	s[71] = FloatBits(StatValue(STAT_FLYING) * 0.1f);
	s[72] = FloatBits(StatValue(STAT_BIKE) * 0.1f);
	s[73] = FloatBits(StatValue(STAT_CYCLING) * 0.1f);
}

void WriteState(u32 ped)
{
	static s32 s[STATE_INTS];
	FillState(s, ped);
	if (++s_seq == 0)
		s_seq = 1;
	s[0] = (s32)STATE_MAGIC;
	s[1] = (s32)s_seq;
	s[STATE_INTS - 1] = (s32)s_seq;
	static bool told = false;
	if (WriteAtomic("state", s, sizeof(s)) && !told)
	{
		told = true;
		Log("first state.bin written");
	}
}

// ---- movers.bin ----
void WriteMovers()
{
	std::vector<s32> out(3);
	int count = 0;
	for (int i = 0; i < RADAR_TRACE_COUNT; i++)
	{
		Trace t = ReadTrace(i);
		if (!t.Tracking() || t.Display() == BLIPDISPLAY_NEITHER)
			continue;
		u32 entity = 0;
		u32 pedType = 0xFF;
		switch (t.Type())
		{
			case BLIPTYPE_CAR:
				entity = PoolAt(POOL_VEHICLES, VEHICLE_SIZE, t.poolIndex);
				break;
			case BLIPTYPE_CHAR:
				entity = PoolAt(POOL_PEDS, PED_SIZE, t.poolIndex);
				if (entity)
				{
					u32 type = Rd32(entity + PED_TYPE);
					if (type < 32)
						pedType = type;
				}
				break;
			case BLIPTYPE_OBJECT:
				entity = PoolAt(POOL_OBJECTS, OBJECT_SIZE, t.poolIndex);
				break;
			default:
				break;
		}
		if (!entity)
			continue;
		Vec p = EntityPos(entity);
		out.push_back(i);
		out.push_back((u8)t.sprite);
		out.push_back((s32)t.colour);
		out.push_back((s32)(t.flags | (pedType << 8)));
		out.push_back(t.Type());
		out.push_back(FloatBits(p.x));
		out.push_back(FloatBits(p.y));
		out.push_back(FloatBits(p.z));
		count++;
	}
	out[0] = (s32)MOVERS_MAGIC;
	out[1] = (s32)++s_moverCounter;
	out[2] = count;
	WriteAtomic("movers", out.data(), out.size() * sizeof(s32));
}

// ---- gangs.bin ----
void WriteGangs(bool hide)
{
	static u8 buf[16 + GANG_CELLS];
	s32 head[4] = {(s32)GANG_MAGIC, (s32)++s_gangSeq, GANG_COLS, GANG_ROWS};
	std::memcpy(buf, head, 16);
	if (hide)
		std::memset(buf + 16, 8, GANG_CELLS);
	else
		std::memcpy(buf + 16, s_gang, GANG_CELLS);
	if (WriteAtomic("gangs", buf, sizeof(buf)))
		s_gangLastHidden = hide ? 1 : 0;
}

// The game's "gang wars active" flag (CGangWars): off until the story reaches "Doberman", and switched off by the
// scripts during missions and phone calls. It also jumps around while a save loads. As in the original mod: off is
// believed at once, on only after it has held for 48 frames (0.8 s) of the game running.
int s_gwRaw = -1;
u64 s_gwRawSince = 0;
bool GangTurfVisible()
{
	const int raw = Rd<u8>(GW_ACTIVE) ? 1 : 0;
	if (raw != s_gwRaw)
	{
		s_gwRaw = raw;
		s_gwRawSince = s_frame;
	}
	return raw && s_frame - s_gwRawSince >= 48;
}

void ScanGangRow()
{
	if (!GangTurfVisible())
	{
		if (s_gangLastHidden != 1)
		{
			WriteGangs(true);
		}
		return;
	}
	float y = 3000.0f - GANG_CELL * (s_gangRow + 0.5f);
	for (int col = 0; col < GANG_COLS; col++)
	{
		Vec p = {-3000.0f + GANG_CELL * (col + 0.5f), y, 20.0f};
		u32 info = ZoneInfoAt(p);
		int owner = 8, best = 0;
		for (int g = 0; g < 8; g++)
		{
			int strength = Rd<u8>(info + g);
			if (strength > best)
			{
				best = strength;
				owner = g;
			}
		}
		s_gang[s_gangRow * GANG_COLS + col] = (u8)owner;
	}
	s_gangRow++;
	if (s_gangRow >= GANG_ROWS || s_gangLastHidden != 0)
	{
		if (s_gangRow >= GANG_ROWS)
			s_gangRow = 0;
		WriteGangs(false);
	}
}

// ---- gangwar.bin ----
void WriteGangWar()
{
	s32 out[14] = {};
	out[0] = (s32)GANGWAR_MAGIC;
	s32 state = Rd<s32>(GW_STATE);
	out[2] = state;
	out[3] = Rd<s32>(GW_GANG1);
	out[4] = Rd<s32>(GW_GANG2);
	float rect[4] = {0, 0, 0, 0};
	Vec attack = RdVec(GW_POINT_OF_ATTACK), start = RdVec(GW_PLAYER_START);
	u32 z = Rd32(GW_ZONE);
	if (state != 0 && IsRamPtr(z))
	{
		float x1 = Rd<s16>(z + 0x10), y1 = Rd<s16>(z + 0x12), x2 = Rd<s16>(z + 0x16), y2 = Rd<s16>(z + 0x18);
		rect[0] = std::min(x1, x2);
		rect[1] = std::min(y1, y2);
		rect[2] = std::max(x1, x2);
		rect[3] = std::max(y1, y2);
		bool has = (attack.x >= rect[0] && attack.x <= rect[2] && attack.y >= rect[1] && attack.y <= rect[3]) ||
				   (start.x >= rect[0] && start.x <= rect[2] && start.y >= rect[1] && start.y <= rect[3]);
		out[5] = 1 | (has ? 2 : 0);
	}
	std::memcpy(&out[6], rect, 16);
	out[10] = FloatBits(attack.x);
	out[11] = FloatBits(attack.y);
	out[12] = FloatBits(start.x);
	out[13] = FloatBits(start.y);
	if (s_warWritten && std::memcmp(&out[2], &s_warLast[2], 12 * sizeof(s32)) == 0)
		return;
	out[1] = (s32)++s_warCounter;
	std::memcpy(s_warLast, out, sizeof(out));
	s_warWritten = true;
	WriteAtomic("gangwar", out, sizeof(out));
}

// ---- cheats: PS2 button sequences ----
using P = PadDualshock2::Inputs;

int ButtonFromName(const std::string& n)
{
	static const std::unordered_map<std::string, int> names = {
		{"UP", P::PAD_UP}, {"DOWN", P::PAD_DOWN}, {"LEFT", P::PAD_LEFT}, {"RIGHT", P::PAD_RIGHT},
		{"TRIANGLE", P::PAD_TRIANGLE}, {"T", P::PAD_TRIANGLE}, {"CIRCLE", P::PAD_CIRCLE}, {"O", P::PAD_CIRCLE},
		{"CROSS", P::PAD_CROSS}, {"X", P::PAD_CROSS}, {"SQUARE", P::PAD_SQUARE}, {"S", P::PAD_SQUARE},
		{"L1", P::PAD_L1}, {"L2", P::PAD_L2}, {"R1", P::PAD_R1}, {"R2", P::PAD_R2},
	};
	auto it = names.find(n);
	return it == names.end() ? -1 : it->second;
}

void AddCheat(const std::string& word, const std::string& buttons)
{
	std::vector<int> seq;
	std::string tok;
	auto flush = [&]() {
		if (!tok.empty())
		{
			int b = ButtonFromName(tok);
			if (b >= 0)
				seq.push_back(b);
			tok.clear();
		}
	};
	for (char c : buttons)
	{
		if (c == ' ' || c == ',' || c == '\t' || c == '\r' || c == '\n')
			flush();
		else
			tok.push_back((char)std::toupper((unsigned char)c));
	}
	flush();
	if (!seq.empty())
		s_cheats[word] = seq;
}

// The PS2 codes for the PC words the app sends. From the PS2 game's code list; any line of PDA/ps2_cheats.txt
// ("WORD = R1 R2 L1 X LEFT ...") adds to or replaces these.
void LoadCheats()
{
	s_cheatsLoaded = true;
	static const char* builtIn[][2] = {
		// Vice City (its own words, VC...; letters and digits only, like every word the inbox passes on): the PS2 codes of the original game
		{"VCHEALTH", "R1 R2 L1 O LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"VCARMOUR", "R1 R2 L1 X LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"VCWEAPONS1", "R1 R2 L1 R2 LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"VCWEAPONS2", "R1 R2 L1 R2 LEFT DOWN RIGHT UP LEFT DOWN DOWN LEFT"},
		{"VCWEAPONS3", "R1 R2 L1 R2 LEFT DOWN RIGHT UP LEFT DOWN DOWN DOWN"},
		{"VCWANTEDUP", "R1 R1 O R2 LEFT RIGHT LEFT RIGHT LEFT RIGHT"},
		{"VCWANTEDDOWN", "R1 R1 O R2 UP DOWN UP DOWN UP DOWN"},
		{"VCSUICIDE", "RIGHT L2 DOWN R1 LEFT LEFT R1 L1 L2 L1"},
		{"VCBIGHEAD", "UP UP DOWN DOWN LEFT RIGHT LEFT RIGHT O X"},
		{"VCOUTFIT", "RIGHT RIGHT LEFT UP L1 L2 LEFT UP DOWN RIGHT"},
		{"VCRICARDO", "L1 L2 R1 R2 DOWN L1 R2 L2"},
		{"VCLANCE", "O L2 LEFT X R1 L1 X L1"},
		{"VCKEN", "RIGHT L1 UP L2 L1 RIGHT R1 L1 X R1"},
		{"VCHILARY", "R1 O R2 L1 RIGHT R1 L1 X R2"},
		{"VCJEZZ", "DOWN L1 DOWN L2 LEFT X R1 L1 X X"},
		{"VCDICK", "R1 L2 R2 L1 RIGHT R2 LEFT X S L1"},
		{"VCPHIL", "RIGHT R1 UP R2 L1 RIGHT R1 L1 RIGHT O"},
		{"VCSONNY", "O L1 O L2 LEFT X R1 L1 X X"},
		{"VCMERCEDES", "R2 L1 UP L1 RIGHT R1 RIGHT UP O T"},
		{"VCCANDY", "O R2 DOWN R1 LEFT RIGHT R1 L1 X L2"},
		{"VCTANK", "O O L1 O O O L1 L2 R1 T O T"},
		{"VCBLOODRING", "UP RIGHT RIGHT L1 RIGHT UP S L2"},
		{"VCBLOODRING2", "DOWN R1 O L2 L2 X R1 L1 LEFT LEFT"},
		{"VCSABRETURBO", "RIGHT L2 DOWN L2 L2 X R1 L1 O LEFT"},
		{"VCHOTRING", "R1 O R2 RIGHT L1 L2 X X S R1"},
		{"VCHOTRING2", "R2 L1 O RIGHT L1 R1 RIGHT UP O R2"},
		{"VCHEARSE", "DOWN R2 DOWN R1 L2 LEFT R1 L1 LEFT RIGHT"},
		{"VCLIMO", "R2 UP L2 LEFT LEFT R1 L1 O RIGHT"},
		{"VCTRASHMASTER", "O R1 O R1 LEFT LEFT R1 L1 O RIGHT"},
		{"VCCADDY", "O L1 UP R1 L2 X R1 L1 O X"},
		{"VCBLOWUPCARS", "R2 L2 R1 L1 L2 R2 S T O T L2 L1"},
		{"VCROADRAGE", "R2 O R1 L2 LEFT R1 L1 R2 L2"},
		{"VCPINKCARS", "O L1 DOWN L2 LEFT X R1 L1 RIGHT X"},
		{"VCBLACKCARS", "O L2 UP R1 LEFT X R1 L1 LEFT O"},
		{"VCFLYINGCARS", "T O T UP LEFT DOWN DOWN DOWN DOWN"},
		{"VCHANDLING", "T R1 R1 LEFT R1 L1 R2 L1"},
		{"VCBOATSDRIVE", "RIGHT R2 O R1 L2 S R1 R2"},
		{"VCINVISIBLECARS", "T L1 T R2 S L1 L1"},
		{"VCFASTCLOCK", "O O L1 S L1 S S S L1 T O T"},
		{"VCSLOWMO", "T UP RIGHT DOWN S R2 R1"},
		{"VCRIOT", "DOWN LEFT UP LEFT X R2 R1 L2 L1"},
		{"VCHOSTILEPEDS", "DOWN UP UP UP X R2 R1 L2 L2"},
		{"VCARMEDPEDS", "R2 R1 X T X T UP DOWN"},
		{"VCARMEDWOMEN", "RIGHT L1 O L2 LEFT X R1 L1 L1 X"},
		// GTA III (G3...): the PS2 codes, read from the game's own list (0x3FB770..: button letters, last pressed first)
		{"G3WEAPONS", "R2 R2 L1 R2 LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"G3MONEY", "R2 R2 L1 L1 LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"G3ARMOUR", "R2 R2 L1 L2 LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"G3HEALTH", "R2 R2 L1 R1 LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"G3WANTEDUP", "R2 R2 L1 R2 LEFT RIGHT LEFT RIGHT LEFT RIGHT"},
		{"G3WANTEDDOWN", "R2 R2 L1 R2 UP DOWN UP DOWN UP DOWN"},
		{"G3TANK", "O O O O O O R1 L2 L1 T O T"},
		{"G3FASTCLOCK", "O O O S S S S S L1 T O T"},
		{"G3BLOWUPCARS", "L2 R2 L1 R1 L2 R2 T S O T L2 L1"},
		{"G3OUTFIT", "RIGHT DOWN LEFT UP L1 L2 UP LEFT DOWN RIGHT"},
		{"G3RIOT", "DOWN UP LEFT UP X R1 R2 L2 L1"},
		{"G3HOSTILEPEDS", "DOWN UP LEFT UP X R1 R2 L1 L2"},
		{"G3ARMEDPEDS", "R2 R1 T X L2 L1 UP DOWN"},
		{"G3FASTGAME", "T UP RIGHT DOWN S L2 L1"},
		{"G3SLOWGAME", "T UP RIGHT DOWN S R1 R2"},
		{"G3INVISIBLECARS", "L1 L1 S R2 T L1 T"},
		{"G3FLYINGCARS", "RIGHT R2 O R1 L2 DOWN L1 R1"},
		{"G3HANDLING", "R1 L1 R2 L1 LEFT R1 R1 T"},
		{"G3GORE", "S L1 O DOWN L1 R1 T RIGHT L1 X"},
		// Liberty City Stories (LC... words): the PS2 codes, read from the game's own table (0x389258, checked in 0x16F030)
		{"LCHEALTH", "L1 R1 X L1 R1 S L1 R1"},
		{"LCARMOUR", "L1 R1 O L1 R1 X L1 R1"},
		{"LCMONEY", "L1 R1 T L1 R1 O L1 R1"},
		{"LCWEAPONS1", "UP S S DOWN LEFT S S RIGHT"},
		{"LCWEAPONS2", "UP O O DOWN LEFT O O RIGHT"},
		{"LCWEAPONS3", "UP X X DOWN LEFT X X RIGHT"},
		{"LCWANTEDUP", "L1 R1 S L1 R1 T L1 R1"},
		{"LCWANTEDDOWN", "L1 L1 T R1 R1 X S O"},
		{"LCTANK", "L1 L1 LEFT L1 L1 RIGHT T O"},
		// Vice City Stories (VS... words): the PS2 codes, read from the game's own table (0x481A70, checked in 0x283C60;
		// stored last button first, each byte the button's code plus an offset by position, as Liberty City Stories)
		{"VSHEALTH", "UP DOWN LEFT RIGHT O O L1 R1"},
		{"VSARMOUR", "UP DOWN LEFT RIGHT S S L1 R1"},
		{"VSMONEY", "UP DOWN LEFT RIGHT X X L1 R1"},
		{"VSWEAPONS1", "LEFT RIGHT X UP DOWN S LEFT RIGHT"},
		{"VSWEAPONS2", "LEFT RIGHT S UP DOWN T LEFT RIGHT"},
		{"VSWEAPONS3", "LEFT RIGHT T UP DOWN O LEFT RIGHT"},
		{"VSWANTEDUP", "UP RIGHT S S DOWN LEFT O O"},
		{"VSWANTEDDOWN", "UP RIGHT T T DOWN LEFT X X"},
		{"VSTANK", "UP L1 DOWN R1 LEFT L1 RIGHT R1"}, // row 13: spawns model 246, the Rhino
		{"HESOYAM", "R1 R2 L1 X LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"LXGIWYL", "R1 R2 L1 R2 LEFT DOWN RIGHT UP LEFT DOWN RIGHT UP"},
		{"PROFESSIONALSKIT", "R1 R2 L1 R2 LEFT DOWN RIGHT UP LEFT DOWN DOWN LEFT"},
		{"KJKSZPJ", "R1 R2 L1 R2 LEFT DOWN RIGHT UP LEFT DOWN DOWN LEFT"},
		{"UZUMYMW", "R1 R2 L1 R2 LEFT DOWN RIGHT UP LEFT DOWN DOWN DOWN"},
		{"TURNUPTHEHEAT", "R1 R1 O R2 LEFT RIGHT LEFT RIGHT LEFT RIGHT"},
		{"OSRBLHH", "R1 R1 O R2 LEFT RIGHT LEFT RIGHT LEFT RIGHT"},
		{"TURNDOWNTHEHEAT", "R1 R1 O R2 UP DOWN UP DOWN UP DOWN"},
		{"ASNAEB", "R1 R1 O R2 UP DOWN UP DOWN UP DOWN"},
		{"AEZAKMI", "O RIGHT O RIGHT LEFT S X UP"},
		{"IWASJUSTWALKINGDOWNTHESTREET", "O RIGHT O RIGHT LEFT S X UP"},
		{"BRINGITON", "O RIGHT O RIGHT LEFT S T UP"},
		{"LJSPQK", "O RIGHT O RIGHT LEFT S T UP"},
		{"AFZLLQLL", "R2 X L1 L1 L2 L2 L2 DOWN"},
		{"PLEASANTLYWARM", "R2 X L1 L1 L2 L2 L2 DOWN"},
		{"ICIKPYH", "R2 X L1 L1 L2 L2 L2 T"},
		{"TOODAMNHOT", "R2 X L1 L1 L2 L2 L2 T"},
		{"ALNSFMZO", "R2 X L1 L1 L2 L2 L2 S"},
		{"DULLDULLDAY", "R2 X L1 L1 L2 L2 L2 S"},
		{"AUIFRVQS", "R2 X L1 L1 L2 L2 L2 O"},
		{"STAYINANDWATCHTV", "R2 X L1 L1 L2 L2 L2 O"},
		{"CFVFGMJ", "R2 X L1 L1 L2 L2 L2 X"},
		{"CANTSEEWHEREIMGOING", "R2 X L1 L1 L2 L2 L2 X"},
		{"ROCKETMAN", "L1 L2 R1 R2 UP DOWN LEFT RIGHT L1 L2 R1 R2 UP DOWN LEFT RIGHT"},
		{"YECGAA", "L1 L2 R1 R2 UP DOWN LEFT RIGHT L1 L2 R1 R2 UP DOWN LEFT RIGHT"},
		{"BUFFMEUP", "T UP UP LEFT RIGHT S O LEFT"},
		{"BTCDBCB", "T UP UP LEFT RIGHT S O DOWN"},
		{"KVGYZQK", "T UP UP LEFT RIGHT S O RIGHT"},
		{"AIWPRTON", "O O L1 O O O L1 L2 R1 T O T"},
		{"FULLCLIP", "L1 R1 S R1 LEFT R2 R1 LEFT S DOWN L1 L1"},
		{"WANRLTW", "L1 R1 S R1 LEFT R2 R1 LEFT S DOWN L1 L1"},
		{"BAGUVIX", "DOWN X RIGHT LEFT RIGHT R1 RIGHT DOWN UP T"},
		{"CVWKXAM", "DOWN LEFT L1 DOWN DOWN R2 DOWN L2 DOWN"},
		{"NATURALTALENT", "S L2 X R1 L2 L2 LEFT R1 RIGHT L1 L1 L1"},
		{"OGXSDAG", "L1 R1 T DOWN R2 X L1 UP L2 L2 L1 L1"},
		{"EHIBXQS", "O T T UP O R1 L2 UP T L1 L1 L1"},
		{"PROFESSIONALKILLER", "DOWN S X LEFT R1 R2 LEFT DOWN DOWN L1 L1 L1"},
		{"IAVENJQ", "UP LEFT X T R1 O O O L2"},
		{"KANGAROO", "UP UP T T UP UP LEFT RIGHT S R2 R2"},
		{"CJPHONEHOME", "T S O O S O O L1 L2 L2 R1 R2"},
		{"MUNASEF", "X X S R1 L1 X DOWN LEFT X"},
		{"AIYPWZQP", "LEFT RIGHT L1 L2 R1 R2 R2 UP DOWN RIGHT L1"},
		{"SZCMAWO", "RIGHT L2 DOWN R1 LEFT LEFT R1 L1 L2 L1"},
		{"JUMPJET", "T T S O X L1 L1 DOWN UP"},
		{"OHDUDE", "O X L1 O O L1 O R1 R2 L2 L1 L1"},
		{"KGGGDKP", "T T S O X L1 L2 DOWN DOWN"},
		{"URKQSRK", "O UP L1 L2 DOWN R1 L1 L1 LEFT LEFT X T"},
		{"AGBDLCID", "RIGHT UP R1 R1 R1 DOWN T T X O L1 L1"},
		{"AKJJYGLC", "LEFT LEFT DOWN DOWN UP UP S O T R1 R2"},
		{"KRIJEBR", "R2 UP L2 LEFT LEFT R1 L1 O RIGHT"},
		{"CQZIJMB", "DOWN R1 O L2 L2 X R1 L1 LEFT LEFT"},
		{"VPJTQWV", "R1 O R2 RIGHT L1 L2 X X S R1"},
		{"RZHSUEW", "O L1 UP R1 L2 X R1 L1 O X"},
		{"AMOMHRER", "R1 UP LEFT RIGHT R2 UP RIGHT S RIGHT L2 L1 L1"},
		{"EEGCYXT", "R2 L1 L1 RIGHT RIGHT UP UP X L1 LEFT"},
		{"AQTBCODX", "DOWN R2 DOWN R1 L2 LEFT R1 L1 LEFT RIGHT"},
		{"UBHYZHQ", "O R1 O R1 LEFT LEFT R1 L1 O RIGHT"},
		{"CPKTNWT", "R2 L2 R1 L1 L2 R2 S T O T L2 L1"},
		{"LLQPFBN", "O L1 DOWN L2 LEFT X R1 L1 RIGHT O"},
		{"IOWDLAC", "O L2 UP R1 LEFT X R1 L1 LEFT O"},
		{"RIPAZHA", "S DOWN L2 UP L1 O UP X LEFT"},
		{"AFSNMSMW", "R2 O UP L1 RIGHT R1 RIGHT UP S T"},
		{"PGGOMOY", "T R1 R1 LEFT R1 L1 R2 L1"},
		{"VKYPQCF", "UP X T X T X S R2 RIGHT"},
		{"ZEIIVG", "RIGHT R1 UP L2 L2 LEFT R1 L1 R1 R1"},
		{"YLTEICZ", "R2 O R1 L2 LEFT R1 L1 R2 L2"},
		{"WHEELSONLYPLEASE", "T L1 T R2 S L1 L1"},
		{"XJVSNAJ", "S L1 R1 RIGHT X UP L1 LEFT LEFT"},
		{"OFVIAC", "LEFT LEFT L2 R1 RIGHT S S L1 L2 X"},
		{"CWJXUOC", "UP DOWN L1 L1 L2 L2 L1 L2 R1 R2"},
		{"YSOHNUL", "O O L1 S L1 S S S L1 T O T"},
		{"SPEEDITUP", "T UP RIGHT DOWN L2 L1 S"},
		{"SLOWITDOWN", "T UP RIGHT DOWN S R2 R1"},
		{"STATEOFEMERGENCY", "DOWN LEFT UP LEFT X R2 R1 L2 L1"},
		{"FOOOXFT", "R2 R1 X T X T UP DOWN"},
		{"SJMAHPE", "DOWN S UP R2 R2 UP RIGHT RIGHT UP"},
		{"MROEMZH", "L2 UP R1 R1 LEFT R1 R1 R2 RIGHT DOWN"},
		{"ASBHGRB", "L1 O T L1 L1 S L2 UP DOWN LEFT"},
		{"CIKGCGX", "UP UP DOWN DOWN S O L1 R1 T DOWN"},
	};
	for (auto& c : builtIn)
		AddCheat(c[0], c[1]);
	int extra = 0;
	if (FILE* f = std::fopen(PDA_DIR "ps2_cheats.txt", "r"))
	{
		char line[512];
		while (std::fgets(line, sizeof(line), f))
		{
			std::string l(line);
			size_t eq = l.find('=');
			if (l.empty() || l[0] == '#' || eq == std::string::npos)
				continue;
			std::string word;
			for (char c : l.substr(0, eq))
				if (std::isalnum((unsigned char)c))
					word.push_back((char)std::toupper((unsigned char)c));
			if (!word.empty())
			{
				AddCheat(word, l.substr(eq + 1));
				extra++;
			}
		}
		std::fclose(f);
	}
	Log("%zu PS2 cheat codes known (%d from ps2_cheats.txt)", s_cheats.size(), extra);
}

void TypeCheat(const std::string& word)
{
	if (!s_cheatsLoaded)
		LoadCheats();
	auto it = s_cheats.find(word);
	if (it == s_cheats.end())
	{
		Log("cheat '%s': no PS2 button code for it (add one to ps2_cheats.txt)", word.c_str());
		return;
	}
	Log("cheat '%s': pressing %zu buttons", word.c_str(), it->second.size());
	for (int b : it->second)
	{
		s_padSteps.push_back({b, 4, true});
		s_padSteps.push_back({b, 4, false});
	}
}

void StepPad()
{
	if (s_padFramesLeft > 0)
	{
		s_padFramesLeft--;
		return;
	}
	if (s_padSteps.empty())
		return;
	PadStep st = s_padSteps.front();
	s_padSteps.pop_front();
	if (st.input >= 0)
		Pad::SetControllerState(0, (u32)st.input, st.down ? 1.0f : 0.0f);
	s_padFramesLeft = st.frames - 1;
}

// ---- pda_in.bin ----
void ChooseSlot(u32 ped, int slot)
{
	u32 data = Rd32(ped + PED_PLAYER_DATA);
	if (!IsRamPtr(data))
		return;
	Wr<s8>(data + PLAYER_DATA_CHOSEN_WEAPON, (s8)slot);
	Log("weapon: slot %d chosen", slot);
}

void EquipWeapon(u32 ped, int weaponType)
{
	// as the PC: choose the slot, and the game switches to it (and loads the weapon's model)
	for (int slot = 0; slot < NUM_WEAPON_SLOTS; slot++)
	{
		if ((weaponType == 0 && slot == 0) ||
			(weaponType != 0 && Rd<s32>(ped + PED_WEAPONS + slot * WEAPON_SIZE + WEAPON_TYPE) == weaponType))
		{
			ChooseSlot(ped, slot);
			return;
		}
	}
}

// The PC game's RemoveDetonatorProjectiles is a function, which a write can't call: do as a player does,
// take the detonator out and press fire (Circle on the PS2) on the emulated pad.
void Detonate(u32 ped)
{
	if (Rd<u8>(ped + PED_FLAGS_IN_VEHICLE) & 1)
	{
		Log("detonate: CJ is in a vehicle; get out to use the detonator");
		return;
	}
	for (int slot = 0; slot < NUM_WEAPON_SLOTS; slot++)
	{
		if (Rd<s32>(ped + PED_WEAPONS + slot * WEAPON_SIZE + WEAPON_TYPE) == WEAPONTYPE_DETONATOR)
		{
			ChooseSlot(ped, slot);
			s_padSteps.push_back({-1, 20, false}); // let the game switch to it
			s_padSteps.push_back({(int)PadDualshock2::Inputs::PAD_CIRCLE, 6, true});
			s_padSteps.push_back({(int)PadDualshock2::Inputs::PAD_CIRCLE, 4, false});
			Log("detonate: detonator taken out (slot %d), pressing fire", slot);
			return;
		}
	}
	Log("detonate: CJ has no detonator");
}

void RunCommand(u32 ped, int id)
{
	if (id == CMD_DETONATE)
	{
		Detonate(ped);
	}
	else if (id >= CMD_HOUR)
	{
		Wr<u8>(CLOCK_HOURS, (u8)((id - CMD_HOUR) % 24));
		Wr<u8>(CLOCK_MINUTES, 0);
	}
	else if (id >= CMD_WEATHER)
	{
		s16 w = (s16)(id - CMD_WEATHER);
		Wr<s16>(WEATHER_OLD, w);
		Wr<s16>(WEATHER_NEW, w);
		Wr<s16>(WEATHER_FORCED, w);
	}
	else if (id >= CMD_WANTED)
	{
		int level = std::min(id - CMD_WANTED, 6);
		u32 wanted = Rd32(PlayerInfo() + PI_WANTED);
		if (IsRamPtr(wanted) && level >= 0)
		{
			Wr<s32>(wanted + WANTED_OFF_POINTS, WANTED_LEVEL_POINTS[level]);
			Wr<s32>(wanted + WANTED_STARS, level);
		}
	}
	else if (id >= CMD_HEALTH)
	{
		Wr<float>(ped + PED_HEALTH, (float)(id - CMD_HEALTH));
	}
	else if (id == CMD_CHEAT_ARMOUR)
	{
		Wr<float>(ped + PED_ARMOUR, 100.0f);
	}
	else if (id == CMD_CHEAT_MONEY)
	{
		u32 money = PlayerInfo() + PI_MONEY;
		Wr<s32>(money, Rd<s32>(money) + 250000);
	}
	else if (id >= CMD_RADIO)
	{
		int channel = id - CMD_RADIO;
		if (channel >= 0 && channel <= 12)
		{
			// as SET_RADIO_CHANNEL; the PC's MP3 player (11) and off (12) are both off here
			s32 station = channel >= 11 ? RS_OFF : channel + 1;
			Wr<s32>(RADIO + RADIO_SCRIPT_RETUNE, station);
			Log("radio: station %d", station);
		}
	}
	else if (id >= 0)
	{
		EquipWeapon(ped, id);
	}
}

// The waypoint: a coordinate blip with the waypoint sprite, written straight into the last radar trace (the game
// hands out the first free one, so the last stays ours while it is marked used).
void SetWaypoint(bool active, float x, float y)
{
	constexpr int slot = RADAR_TRACE_COUNT - 1;
	u32 a = RADAR_TRACES + slot * RADAR_TRACE_SIZE;
	if (!active)
	{
		if (s_waypointSlot == slot)
		{
			Wr<u8>(a + 0x25, 0x01);      // bright, not tracking
			Wr<u8>(a + 0x26, 0x00);      // neither, unused
			Wr<s8>(a + 0x24, 0);
			s_waypointSlot = -1;
		}
		return;
	}
	if (s_waypointSlot != slot && ((Rd<u8>(a + 0x26) >> 2) & 0xF) != BLIPTYPE_UNUSED)
	{
		Log("waypoint: the last radar slot is in use, not set");
		return;
	}
	Wr<u32>(a + 0x00, 0);                    // colour: red index (the sprite has its own colours)
	Wr<s32>(a + 0x04, 0);
	Wr<float>(a + 0x08, x);
	Wr<float>(a + 0x0C, y);
	Wr<float>(a + 0x10, 0.0f);
	Wr<u16>(a + 0x14, (u16)(Rd<u16>(a + 0x14) + 1));
	Wr<float>(a + 0x18, 1.0f);
	Wr<s16>(a + 0x1C, 1);
	Wr<u32>(a + 0x20, 0);
	Wr<s8>(a + 0x24, (s8)RADAR_SPRITE_WAYPOINT);
	Wr<u8>(a + 0x25, 0x01 | 0x02);           // bright, tracking
	Wr<u8>(a + 0x26, (u8)(BLIPDISPLAY_BLIPONLY | (BLIPTYPE_COORDS << 2)));
	s_waypointSlot = slot;
}

} // namespace (closed for a moment: vc lives directly in SACompanion)
namespace vc
{
void RunCommand(u32 ped, int id);
void SetWaypoint(bool active, float x, float y);
}
namespace
{

// [viceCity]: the commands, waypoint and cheats of Vice City or GTA III go to the vc namespace
void ReadInbox(u32 ped, bool viceCity = false)
{
	struct stat st;
	if (stat(PDA_DIR "pda_in.bin", &st) != 0)
		return;
#if defined(__APPLE__)
	long nsec = st.st_mtimespec.tv_nsec;
#elif defined(_WIN32)
	long nsec = 0;
#else
	long nsec = st.st_mtim.tv_nsec;
#endif
	if (st.st_mtime == s_inMtime && nsec == s_inNsec && st.st_size == s_inSize && std::time(nullptr) - st.st_mtime >= 2)
		return;
	s32 v[INBOX_INTS];
	bool ok = false;
	if (FILE* f = std::fopen(PDA_DIR "pda_in.bin", "rb"))
	{
		ok = std::fread(v, sizeof(s32), INBOX_INTS, f) == (size_t)INBOX_INTS && (u32)v[0] == INBOX_MAGIC;
		std::fclose(f);
	}
	if (!ok)
		return;
	s_inMtime = st.st_mtime;
	s_inNsec = nsec;
	s_inSize = st.st_size;

	if (!s_inboxSeeded)
	{
		s_inboxSeeded = true;
		s_lastCmdSeq = v[1];
		s_lastCheatSeq = v[7];
		s_lastWpSeq = v[3];
		if (v[4] && viceCity)
			vc::SetWaypoint(true, BitsFloat(v[5]), BitsFloat(v[6]));
		else if (v[4])
			SetWaypoint(true, BitsFloat(v[5]), BitsFloat(v[6]));
		Log("inbox: started at command %d, cheat %d, waypoint %d", (int)v[1], (int)v[7], (int)v[3]);
		return;
	}
	if (v[1] != s_lastCmdSeq)
	{
		s_lastCmdSeq = v[1];
		if (v[1] != 0)
		{
			Log("inbox: command %d", (int)v[2]);
			if (viceCity)
				vc::RunCommand(ped, v[2]);
			else
				RunCommand(ped, v[2]);
		}
	}
	if (v[3] != s_lastWpSeq)
	{
		s_lastWpSeq = v[3];
		if (viceCity)
			vc::SetWaypoint(v[4] != 0, BitsFloat(v[5]), BitsFloat(v[6]));
		else
			SetWaypoint(v[4] != 0, BitsFloat(v[5]), BitsFloat(v[6]));
	}
	if (v[7] != s_lastCheatSeq)
	{
		s_lastCheatSeq = v[7];
		int len = v[8];
		if (len > 0 && len <= 32)
		{
			char text[33];
			std::memcpy(text, &v[9], 32);
			text[len] = 0;
			std::string word;
			for (int i = 0; i < len; i++)
				if (std::isalnum((unsigned char)text[i]))
					word.push_back((char)std::toupper((unsigned char)text[i]));
			// Vice City's weather has no PS2 cheat (and GTA III's codes are not all known): the PDA sends VCWEATHER<n>
			// or G3WEATHER<n> and the bridge sets it directly
			if (viceCity && word.size() == 10 && (word.rfind("VCWEATHER", 0) == 0 || word.rfind("G3WEATHER", 0) == 0 || word.rfind("LCWEATHER", 0) == 0 || word.rfind("VSWEATHER", 0) == 0) &&
				std::isdigit((unsigned char)word[9]))
				vc::RunCommand(ped, CMD_WEATHER + (word[9] - '0'));
			else
				TypeCheat(word);
		}
	}
}

// ---- switching on ----
bool IsOurGame()
{
	u32 crc = VMManager::GetCurrentCRC();
	if (s_game != Game::Unknown && crc == s_crc)
		return s_game == Game::Yes;
	s_crc = crc;
	if (crc == 0)
	{
		s_game = Game::Unknown;
		return false;
	}
	const std::string serial = VMManager::GetDiscSerial();
	bool known = false;
	const Version* found = nullptr;
	for (const Version& v : VERSIONS)
	{
		if (serial != v.serial)
			continue;
		known = true;
		bool match = true;
		for (const CodeWord& w : v.signature)
			match = match && Rd32(w.addr) == w.value;
		if (match)
		{
			found = &v;
			break;
		}
	}
	if (!found && known)
	{
		// the serial matches but the code doesn't: a version without a table, or the ELF isn't loaded yet
		s_game = Game::Unknown;
		return false;
	}
	s_game = found ? Game::Yes : Game::No;
	if (found)
	{
		s_version = found;
		for (size_t i = 0; i < NUM_VERSION_ADDRS; i++)
			*VERSION_ADDRS[i] = found->addrs[i];
		Console.WriteLn("SACompanion: GTA San Andreas %s (%s) detected", found->name, found->serial);
	}
	return found != nullptr;
}

bool CheckFolder()
{
	struct stat st;
	bool on = stat(PDA_DIR, &st) == 0 && S_ISDIR(st.st_mode);
	if (on && !s_enabled)
	{
		s_enabled = true;
		static const char* stale[] = {"state.bin", "blips.bin", "movers.bin", "gangs.bin", "gangwar.bin"};
		for (const char* name : stale)
		{
			char p[128];
			std::snprintf(p, sizeof(p), PDA_DIR "%s", name);
			unlink(p);
		}
		unlink(PDA_DIR "restart.flag");
		std::memset(s_gang, 8, sizeof(s_gang));
		if (access(PDA_DIR "pda_in.bin", F_OK) != 0)
			s_inboxSeeded = true;
		// this folder is shared by every game's bridge: the game itself is named once it is recognised
		if (s_version)
			Log("SA Companion bridge on (ARMSX2, GTA San Andreas PS2 %s), folder " PDA_DIR, s_version->name);
		else
			Log("PDA bridge on (ARMSX2), folder " PDA_DIR);
		// the app reads this line in PROTECTED mode to tell whether the game side is up to date
		Log("MODVERSION 1000");
	}
	return s_enabled;
}
} // namespace

// ---- Loading turbo ----
// The game's loading screens are bound by the emulated CPU (unpacking the world), not by the disc: Fast CDVD
// barely changes them. So while the disc is being read and CJ is not in the world yet, the emulator runs
// unlimited, and back at normal speed as soon as he is. The memory card counts too: loading a save reads it for a
// few seconds ("Loading data...") between two disc loads. Off by default: on with the file PDA/ps2_turbo_on
// (the launcher's "Fast loading" line).
// Needs the PDA folder, like the rest of the bridge.
namespace
{
std::atomic<u32> s_discReads{0};
std::atomic<u32> s_cardReads{0};
u32 s_lastCardReads = 0;
u64 s_lastCardFrame = 0;
u32 s_lastReads = 0;
u64 s_lastReadFrame = 0;
bool s_turbo = false;
int s_turboAllowed = -1; // -1 not checked yet
int s_loadingFrames = 0; // frames in a row that look like loading

void StopTurbo()
{
	if (!s_turbo)
		return;
	s_turbo = false;
	if (VMManager::GetLimiterMode() == LimiterModeType::Unlimited)
		VMManager::SetLimiterMode(LimiterModeType::Nominal);
}

void StepTurbo(bool playerReady, bool viceCity = false)
{
	if (s_turboAllowed < 0)
		s_turboAllowed = access(PDA_DIR "ps2_turbo_on", F_OK) == 0;
	const u32 reads = s_discReads.load(std::memory_order_relaxed);
	if (reads != s_lastReads)
	{
		s_lastReads = reads;
		s_lastReadFrame = s_frame;
	}
	// The loading screen is up (CJ already exists halfway through it: the game creates him, then goes on loading the
	// world for many seconds), or nobody is in the world yet and the disc / memory card was read in the last second
	// (the intro, the "Loading data" of the memory card). The loading screen also covers its stretches without reads.
	// CLoadingScreen::Shutdown clears m_bActive but the loading thread keeps drawing the artwork and the progress bar
	// (often 10-15 s) until it sees its stop flag: 0x66CAD8 set by Shutdown, 0x66CADC set when the thread is done.
	// (Vice City: those flags are San Andreas addresses; its loads are caught by the reads before Tommy exists)
	const bool screenUp = !viceCity && (Rd<u8>(LOADING_SCREEN_ACTIVE) != 0 ||
		(Rd<u8>(LOADING_SCREEN_STOPPING) != 0 && Rd<u8>(LOADING_SCREEN_DONE) == 0));
	const bool recentRead = s_lastReadFrame && s_frame - s_lastReadFrame < 60;
	// The memory card: "Loading data" comes after the loading screen, with CJ already there. In play the card is
	// only read while saving, which is a menu as well.
	const u32 cardReads = s_cardReads.load(std::memory_order_relaxed);
	if (cardReads != s_lastCardReads)
	{
		s_lastCardReads = cardReads;
		s_lastCardFrame = s_frame;
	}
	const bool recentCard = s_lastCardFrame && s_frame - s_lastCardFrame < 60;
	const bool loading = s_turboAllowed && (screenUp || recentCard || (!playerReady && recentRead));
	s_loadingFrames = loading ? s_loadingFrames + 1 : 0;
	// a few frames in a row first: a one-frame gap in the player pointer in the world is not a loading screen
	if (loading && !s_turbo && s_loadingFrames >= 10)
	{
		// only from normal speed: a fast-forward or slow motion the player chose stays theirs
		if (VMManager::GetLimiterMode() != LimiterModeType::Nominal)
			return;
		VMManager::SetLimiterMode(LimiterModeType::Unlimited);
		s_turbo = true;
	}
	else if (s_turbo && !loading)
		StopTurbo();
}
} // namespace

void NoteLoadActivity()
{
	s_discReads.fetch_add(1, std::memory_order_relaxed);
}

void NoteCardRead()
{
	s_cardReads.fetch_add(1, std::memory_order_relaxed);
}

// ---- GTA Vice City PS2 (USA v1.40, SLUS-20552) and GTA III PS2 (USA v1.40, SLUS-20062) ----
// The same files for the PDA (state.bin, blips.bin), from the addresses in docs/addresses-SLUS-20552-v1.40.md
// and docs/addresses-SLUS-20062-v1.40.md. The two games are built alike: one table of addresses each.
// Commands, cheats (typed on the pad), the HUD switch, the waypoint and fast loading.
namespace vc
{
struct Def
{
	const char* serial;
	const char* name; // for the log
	CodeWord signature[2];
	u32 players, playerInfoSize, playerInFocus, piMoney;
	u32 piMaxHealth; // u8, 0 if the game has none
	u32 pedHealth, pedArmour, pedVehicle, pedInVehicle;
	u32 pedWeapons, weaponSize;
	int numWeaponSlots;
	s32 maxWeaponType;
	u32 pedActiveSlot;
	// CPlayerPed's chosen slot: the weapon buttons step it, and when it differs from the active slot the game
	// switches to it itself (ProcessWeaponSwitch)
	u32 pedChosenSlot;
	bool slotIsWeapon; // GTA III: slot n holds weapon n
	u32 pedWanted, wantedLevel; // CWanted*: +0 chaos, + wantedLevel the stars
	s32 wantedChaos[7];
	u32 maxWantedLevel; // s32: the level the story allows
	u32 clockHours, clockMinutes;
	u32 poolPeds, poolVehicles, poolObjects;
	u32 pedSize, vehicleSize, objectSize;
	u32 vehRadio; // u8: stations 0-8, anything else off
	// cMusicManager's retune: the radio button adds a press and restarts the countdown;
	// at zero the game adds the presses to the car's station (mod 10, 9 = off) and changes the music
	u32 retunePresses;
	bool retunePressesByte; // GTA III keeps the presses in a byte, Vice City in an int
	u32 retuneCounter;
	u32 weatherOld, weatherNew, weatherForced; // s16, as ForceWeatherNow
	s16 maxWeather;
	// CRadar::ms_RadarTrace and the fields of a trace
	u32 traces;
	int traceCount;
	u32 traceSize;
	u32 trIndex, trDim, trInUse, trShortRange, trRadius, trScale, trDisplay, trSprite;
	// CHud's draw flag: the whole HUD, radar included, is drawn only while it is 1
	u32 hudDraw;
	// Vice City: the pause menu's map draws the blips through the same flag, so it stays 1 while this is set (0: none)
	u32 menuActive;
	float worldHalf;
	// Liberty City Stories: the CWanted is inside the ped (pedWanted is its offset, not a pointer's)
	bool wantedInline = false;
	// where a trace keeps its 3D position (LCS: a 16-byte vector after the 2D one and its z)
	u32 trPos3D = 0x14;
	// the radio's stations (0 .. numStations - 1, numStations is off): the button steps them modulo numStations + 1
	int numStations = 9;
	// Vice City Stories: the traces are inside CRadar's object, reached through a pointer (traces is then their offset)
	u32 tracesPtr = 0;
	// Vice City Stories: a trace's flags are bits of the word at + 0x20 (bit 2 in use, bits 5-7 display),
	// the sprite a byte at + 0x29, the position a vector at + 0x10
	bool packedTraces = false;
	// Vice City Stories: the HUD's draw flag (an int) is inside an object reached through a pointer
	u32 hudDrawPtr = 0;
	// Vice City Stories: no in-vehicle byte; the ped's state (s32) says it, as FindPlayerVehicle tests
	u32 pedState = 0;
	s32 vehicleStates[8] = {};
};

constexpr Def VC_DEF = {
	"SLUS-20552", "Vice City USA v1.40",
	{{0x00289E50, 0x9384F008}, {0x00289E54, 0x2403016C}}, // FindPlayerPed: lbu a0, PlayerInFocus(gp); addiu v1, zero, 364
	0x005C6EC0, 0x16C, 0x004B0DF8, 0x0A0,
	0x13F,
	0x368, 0x36C, 0x3BC, 0x3C0,
	0x41C, 0x18,
	10,
	36,
	0x518,
	0x628,
	false,
	0x610, 0x20,
	{0, 70, 200, 570, 1220, 2420, 4820}, // CWanted::SetWantedLevel (0x29E490)
	0x004AD72C,
	0x004B09F8, 0x004B09FC,
	0x004B0B9C, 0x004B0BA0, 0x004B0BAC,
	0x700, 0x650, 0x1A0,
	0x238,
	0x004B12C4, false,
	0x004B12C8,
	0x004B11BC, 0x004B11C0, 0x004B11C4, // ForceWeatherNow 0x2DB930
	5,
	0x005C1160, 75, 0x38,
	0x24, 0x26, 0x27, 0x28, 0x2C, 0x30, 0x32, 0x34,
	0x004B10B4, // CHud::Draw (0x2D0CF0)
	0x005B1BCD, // FrontEndMenuManager (0x5B1AA0): the game draws the menu (0x26D130) only while it is set
	2600.0f,
};
// Vice City's other versions: the same structures, the globals moved in four blocks (each address found in the
// other builds by the code that uses it, los-santos-link/addresses-VC-versions.md). The signature's first word
// reads PlayerInFocus through gp, so its offset changes with the version
constexpr Def VcVersion(const char* serial, const char* name, u32 lbuPlayerInFocus,
	u32 code, u32 clock, u32 world, u32 audio, u32 data)
{
	Def v = VC_DEF;
	v.serial = serial;
	v.name = name;
	for (CodeWord& w : v.signature)
		w.addr += code;
	v.signature[0].value = lbuPlayerInFocus;
	v.clockHours += clock;
	v.clockMinutes += clock;
	// player in focus, the pools, the story's wanted level
	v.playerInFocus += world;
	v.maxWantedLevel += world;
	v.poolPeds += world;
	v.poolVehicles += world;
	v.poolObjects += world;
	// the radio's retune, the weather, the HUD's draw flag
	v.retunePresses += audio;
	v.retuneCounter += audio;
	v.weatherOld += audio;
	v.weatherNew += audio;
	v.weatherForced += audio;
	v.hudDraw += audio;
	// the players, the radar's traces, the menu
	v.players += data;
	v.traces += data;
	v.menuActive += data;
	return v;
}

constexpr Def VC_VERSIONS[] = {
	VC_DEF,
	VcVersion("SLUS-20552", "Vice City USA v2.01", 0x9384F010, 0x5850, 0x9680, 0x9688, 0x9680, 0x9E00),
	VcVersion("SLUS-20552", "Vice City USA v3.00", 0x9384F010, 0x5BD0, 0x9D80, 0x9D88, 0x9D80, 0xA500),
	VcVersion("SLES-51061", "Vice City Europe v1.50", 0x9384F108, 0x0B70, 0x0E80, 0x0E80, 0x0E80, 0x0E80),
	VcVersion("SLES-51061", "Vice City Europe v2.03", 0x9384F108, 0x09C0, 0x0D80, 0x0D80, 0x0D70, 0x1500),
	VcVersion("SLES-51061", "Vice City Europe v3.00", 0x9384F110, 0x69E0, 0xAF80, 0xAF88, 0xAF80, 0xB700),
};


constexpr Def III_DEF = {
	"SLUS-20062", "GTA III USA v1.40",
	{{0x00291560, 0x9384BB68}, {0x00291564, 0x3C020051}}, // FindPlayerPed: lbu a0, PlayerInFocus(gp); lui v0, 0x51
	0x00510380, 0x114, 0x004169D8, 0x0A8,
	0,
	0x300, 0x304, 0x354, 0x358,
	0x3AC, 0x14,
	13,
	12,
	0x4B4,
	0x578, // ProcessWeaponSwitch (0x1E9DC0)
	true,
	0x560, 0x18,
	{0, 60, 220, 420, 820, 1620, 3220}, // CWanted::SetWantedLevel (0x2A2A70)
	0x004143F8,
	0x004166E4, 0x004166E8,
	0x00416858, 0x0041685C, 0x00416868,
	0x5B0, 0x650, 0x1E0,
	0x258,
	0x00416DA8, true,
	0x00416DAC,
	0x00416C80, 0x00416C84, 0x00416C88, // ForceWeatherNow 0x2DB7B0
	3,
	0x00509C30, 32, 0x30,
	0x20, 0x22, 0x23, 0, 0x24, 0x28, 0x2A, 0x2C,
	0x00416BE0, // CHud::Draw (0x2CF5F0); its other test, 0x4F1913, is the camera's cutscene widescreen
	0,          // no map in GTA III's pause menu
	2600.0f,
};
// GTA III's European versions: the same structures, the globals moved (los-santos-link/addresses-III-versions.md)
constexpr Def IiiVersion(const char* name, u32 code, u32 maxWanted, u32 world, u32 rest)
{
	Def v = III_DEF;
	v.serial = "SLES-50330";
	v.name = name;
	for (CodeWord& w : v.signature)
		w.addr += code;
	v.signature[0].value = 0x9384BB70; // lbu a0, PlayerInFocus(gp): gp moved
	v.maxWantedLevel += maxWanted;
	// player in focus, the pools
	v.playerInFocus += world;
	v.poolPeds += world;
	v.poolVehicles += world;
	v.poolObjects += world;
	// the clock, the radio's retune, the weather, the HUD's draw flag, the players, the radar's traces
	v.clockHours += rest;
	v.clockMinutes += rest;
	v.retunePresses += rest;
	v.retuneCounter += rest;
	v.weatherOld += rest;
	v.weatherNew += rest;
	v.weatherForced += rest;
	v.hudDraw += rest;
	v.players += rest;
	v.traces += rest;
	return v;
}

constexpr Def III_VERSIONS[] = {
	III_DEF,
	IiiVersion("GTA III Europe v1.40", 0x0AF0, 0x1290, 0x1288, 0x1280),
	IiiVersion("GTA III Europe v1.60", 0x0C30, 0x1510, 0x1508, 0x1500),
};


// Liberty City Stories (USA v1.01, SLUS-21423, ELF CRC 7EA439F5): los-santos-link/addresses-SLUS-21423-v1.01.md
constexpr Def LCS_DEF = {
	"SLUS-21423", "Liberty City Stories USA v1.01",
	{{0x00107368, 0x3C03003E}, {0x0010736C, 0x90639BC8}}, // FindPlayerPed: lui v1, 0x3e; lbu v1, PlayerInFocus(v1)
	0x00408E40, 0x190, 0x003D9BC8, 0x0BC, // the money cheat (0x16DB40) adds to PlayerInfo + 0xBC
	0,
	0x4B8, 0x4BC, 0x534, 0x538, // FindPlayerVehicle (0x107278): ped + 0x538 set, then ped + 0x534
	0x594, 0x1C, // CPed::GiveWeapon (0x1E1180): 28-byte slots, ammo at + 0xC
	10,
	36, // the same weapon numbers as Vice City (the weapon cheats, 0x16C838)
	0x6B8,
	0xB64, // ProcessWeaponSwitch (0x34BE08)
	false,
	0x7F0, 0x20, // inside the ped: the wanted cheat (0x16DC90) calls SetWantedLevel (0x2F4D00) on ped + 0x7F0
	{0, 70, 200, 570, 1220, 2420, 4820}, // CWanted::SetWantedLevel (0x2F4C48)
	0x003D829C,
	0x003D9B74, 0x003D9B80,
	0x003D5AE8, 0x003D5AEC, 0x003D5AF8,
	0xCD0, 0x780, 0x220,
	0x2A0, // cMusicManager::DisplayRadioStationName (0x16A670): stations 0-9, 10 off
	0x003D0790, false, // the presses (s32), stepped modulo 11 (0x1684D0, applied in 0x16A1A8)
	0x003D96E8, // the countdown the button sets to 9
	0x003D9CAA, 0x003D9CAC, 0x003DA190, // ForceWeatherNow 0x325728
	4,
	0x003F6360, 75, 0x50, // CRadar::SetCoordBlip 0x119120
	0x30, 0x32, 0x33, 0x34, 0x38, 0x3C, 0x3E, 0x40,
	0x003D9C84, // CHud::Draw (0x23F438) and DrawBlips (0x117C08) test it
	0x003D9CB4, // 1 while the pause menu is up (read by CHud::Draw): the menu's map draws the blips through the HUD flag.
	            // Not 0x43BCD4 (menu manager + 0xE4): DrawBlips skips when that one is 1
	2600.0f,
	true,
	0x20,
	10,
};

constexpr Def VCS_DEF = {
	"SLUS-21590", "Vice City Stories USA v1.00",
	{{0x0024A430, 0x3C04004D}, {0x0024A434, 0x24050190}}, // FindPlayerPed: lui a0, 0x4d; addiu a1, zero, 400
	0x004E4910, 0x190, 0x004CD128, 0x0BC,
	0x174,
	0x4E4, 0x4E8, 0x480, 0, // in a vehicle by the ped's state (pedState below)
	0x578, 0x1C,
	10,
	39, // its own weapon numbers (0-39), not Vice City's
	0x789,
	0xCC8,
	false,
	0x900, 0x20, // inside the ped
	{0, 60, 200, 570, 1220, 2420, 4820},
	0x00489EE8,
	0x004CD148, 0x004CD149,
	0x00487A94, 0x00487A98, 0x00487AA4,
	0xD20, 0x8C0, 0x220,
	0x2BA,
	0x0048613C, false,
	0x004E4810,
	0x004CD29E, 0x004CD2A0, 0x004CD608,
	4,
	0x280, 75, 0x30, // CRadar's object + 0x280 (SetCoordBlip 0x114F00)
	0x2A, 0, 0, 0, 0x24, 0x28, 0, 0x29,
	0x242C, // through hudDrawPtr
	0x004CD2AC, // 1 while the pause menu is up (the game clears it at start, 0x2F48C8; the HUD reads it, 0x31C8DC)
	2600.0f,
	true,
	0x10,
	9,
	0x0048F548,
	true,
	0x0048F374,
	0x8C4, {50, 51, 55, 57, 58, 60, 63, 69},
};
// The Stories games' European versions (los-santos-link/addresses-Stories-versions.md): the same structures,
// the globals moved
constexpr Def LcsEurope()
{
	Def v = LCS_DEF;
	v.serial = "SLES-54135";
	v.name = "Liberty City Stories Europe v1.01";
	v.signature[1].value = 0x90639DC8; // lbu v1, PlayerInFocus(v1): moved with it
	for (u32* a : {&v.players, &v.playerInFocus, &v.clockHours, &v.clockMinutes, &v.retunePresses, &v.retuneCounter,
			 &v.weatherOld, &v.weatherNew, &v.weatherForced, &v.traces, &v.hudDraw, &v.menuActive})
		*a += 0x200;
	// the pools and the story's wanted level (read through gp, 0x3D70F0 here)
	for (u32* a : {&v.poolPeds, &v.poolVehicles, &v.poolObjects, &v.maxWantedLevel})
		*a += 0x220;
	return v;
}

constexpr Def VcsEurope()
{
	Def v = VCS_DEF;
	v.serial = "SLES-54622";
	v.name = "Vice City Stories Europe v1.00";
	for (CodeWord& w : v.signature)
		w.addr += 0x188;
	// every global moved by the same amount (traces and hudDraw are offsets inside objects, not addresses)
	for (u32* a : {&v.players, &v.playerInFocus, &v.maxWantedLevel, &v.clockHours, &v.clockMinutes, &v.poolPeds,
			 &v.poolVehicles, &v.poolObjects, &v.retunePresses, &v.retuneCounter, &v.weatherOld, &v.weatherNew,
			 &v.weatherForced, &v.menuActive, &v.tracesPtr, &v.hudDrawPtr})
		*a += 0x300;
	return v;
}

constexpr Def LCS_VERSIONS[] = {LCS_DEF, LcsEurope()};
constexpr Def VCS_VERSIONS[] = {VCS_DEF, VcsEurope()};


const Def* G = nullptr;

constexpr u32 ENT_FORWARD = 0x010; // the matrix is inside the entity
constexpr u32 ENT_POS = 0x030;
constexpr s32 RETUNE_DELAY = 8; // a short pause, as after a button press
int s_waypointSlot = -1;

Game s_game = Game::Unknown;
u32 s_crc = 0;
bool s_tracesLogged = false;

bool Matches(const Def& d)
{
	if (VMManager::GetDiscSerial() != d.serial)
		return false;
	for (const CodeWord& w : d.signature)
		if (Rd32(w.addr) != w.value)
			return false;
	return true;
}

bool IsIt()
{
	u32 crc = VMManager::GetCurrentCRC();
	if (s_game != Game::Unknown && crc == s_crc)
		return s_game == Game::Yes;
	s_crc = crc;
	const std::string serial = VMManager::GetDiscSerial();
	if (crc == 0 || (serial != VC_DEF.serial && serial != "SLES-51061" && serial != III_DEF.serial && serial != "SLES-50330" && serial != LCS_DEF.serial && serial != "SLES-54135" && serial != VCS_DEF.serial && serial != "SLES-54622"))
	{
		s_game = crc == 0 ? Game::Unknown : Game::No;
		return false;
	}
	G = nullptr;
	for (const Def& v : VC_VERSIONS)
		if (!G && v.serial == serial && Matches(v))
			G = &v;
	for (const Def& v : III_VERSIONS)
		if (!G && v.serial == serial && Matches(v))
			G = &v;
	for (const Def& v : LCS_VERSIONS)
		if (!G && v.serial == serial && Matches(v))
			G = &v;
	for (const Def& v : VCS_VERSIONS)
		if (!G && v.serial == serial && Matches(v))
			G = &v;
	// the serial matches but not the code: the boot program, or another version
	s_game = G ? Game::Yes : Game::Unknown;
	if (G)
		Console.WriteLn("SACompanion: %s (%s) detected", G->name, G->serial);
	return G != nullptr;
}

u32 PlayerInfo() { return G->players + Rd<u8>(G->playerInFocus) * G->playerInfoSize; }

// the player's CWanted, or 0
u32 Wanted(u32 ped)
{
	if (G->wantedInline)
		return ped + G->pedWanted;
	u32 w = Rd32(ped + G->pedWanted);
	return IsRamPtr(w) ? w : 0;
}

u32 PlayerPed()
{
	u32 ped = Rd32(PlayerInfo());
	return IsRamPtr(ped) ? ped : 0;
}

// the car the player drives or rides in, or 0
u32 PedVehicle(u32 ped)
{
	bool in;
	if (G->pedState)
	{
		s32 st = Rd<s32>(ped + G->pedState);
		in = st != 0 && std::find(std::begin(G->vehicleStates), std::end(G->vehicleStates), st) != std::end(G->vehicleStates);
	}
	else
		in = Rd<u8>(ped + G->pedInVehicle) != 0;
	u32 v = in ? Rd32(ped + G->pedVehicle) : 0;
	return IsRamPtr(v) ? v : 0;
}

// the first radar trace, or 0 while the radar has none
u32 Traces()
{
	if (!G->tracesPtr)
		return G->traces;
	u32 p = Rd32(G->tracesPtr);
	return IsRamPtr(p) ? p + G->traces : 0;
}

bool TraceInUse(u32 a) { return G->packedTraces ? ((Rd32(a + 0x20) >> 2) & 1) != 0 : Rd<u8>(a + G->trInUse) != 0; }
u16 TraceDisplay(u32 a) { return G->packedTraces ? (u16)((Rd32(a + 0x20) >> 5) & 7) : Rd<u16>(a + G->trDisplay); }
u16 TraceSprite(u32 a) { return G->packedTraces ? (u16)Rd<u8>(a + G->trSprite) : Rd<u16>(a + G->trSprite); }

// CHud's draw flag
void SetHudDraw(int on)
{
	if (!G->hudDrawPtr)
	{
		Wr<u8>(G->hudDraw, (u8)on);
		return;
	}
	u32 p = Rd32(G->hudDrawPtr);
	if (IsRamPtr(p))
		Wr<s32>(p + G->hudDraw, on);
}

void FillState(s32* s, u32 ped)
{
	std::memset(s, 0, STATE_INTS * sizeof(s32));
	u32 vehicle = PedVehicle(ped);
	Vec pos = RdVec(ped + ENT_POS);
	s[2] = FloatBits(pos.x);
	s[3] = FloatBits(pos.y);
	s[4] = FloatBits(pos.z);
	u32 e = vehicle ? vehicle : ped;
	float heading = std::atan2(-RdF(e + ENT_FORWARD), RdF(e + ENT_FORWARD + 4)) * 180.0f / 3.14159265f;
	if (heading < 0.0f)
		heading += 360.0f;
	s[5] = FloatBits(360.0f - heading);
	s[6] = (s32)RdF(ped + G->pedHealth);
	s[7] = (s32)RdF(ped + G->pedArmour);
	s[8] = Rd<s32>(PlayerInfo() + G->piMoney);
	u32 wanted = Wanted(ped);
	s[9] = wanted ? Rd<s32>(wanted + G->wantedLevel) : 0;
	s8 slot = Rd<s8>(ped + G->pedActiveSlot);
	if (slot >= 0 && slot < G->numWeaponSlots)
		s[10] = Rd<s32>(ped + G->pedWeapons + slot * G->weaponSize); // the game's own weapon numbers
	s[11] = vehicle ? 1 : 0;
	s[12] = Rd<u8>(G->clockHours);
	s[13] = Rd<u8>(G->clockMinutes);
	int listed = 0;
	for (int w = 0; w < G->numWeaponSlots && listed < MAX_LISTED_WEAPONS; w++)
	{
		u32 a = ped + G->pedWeapons + w * G->weaponSize;
		s32 type = Rd<s32>(a);
		if (type <= 0 || type > G->maxWeaponType)
			continue;
		s32 total = Rd<s32>(a + 0xC), clip = Rd<s32>(a + 8);
		s32* d = &s[22 + listed * 3];
		d[0] = type;
		d[1] = total > 0 ? total : 0;
		d[2] = clip >= 0 ? clip : -1;
		listed++;
	}
	s[21] = listed;
	// max health as San Andreas's stat (the PDA divides it by 5.69)
	int maxHealth = G->piMaxHealth ? Rd<u8>(PlayerInfo() + G->piMaxHealth) : 100;
	s[67] = FloatBits((maxHealth >= 100 ? maxHealth : 100) * 5.69f);
	// the car radio's station (0-8), 12 when off or on foot, as San Andreas's numbers for "off"
	u8 station = vehicle && G->vehRadio ? Rd<u8>(vehicle + G->vehRadio) : 0xFF;
	s[69] = station < G->numStations ? station : 12;
	// no day of the week in these games: s[14] carries the weather (0 sunny, 1 cloudy, 2 rain, 3 fog, VC: 4 extra sunny, 5 hurricane)
	s16 weather = Rd<s16>(G->weatherNew);
	s[14] = (weather >= 0 && weather <= G->maxWeather) ? weather : 0;
}

void RunCommand(u32 ped, int id)
{
	if (id >= CMD_DETONATE)
	{
		// no remote detonation here yet
	}
	else if (id >= CMD_HOUR)
	{
		Wr<u8>(G->clockHours, (u8)((id - CMD_HOUR) % 24));
		Wr<u8>(G->clockMinutes, 0);
	}
	else if (id >= CMD_WEATHER)
	{
		s16 w = (s16)(id - CMD_WEATHER);
		if (w >= 0 && w <= G->maxWeather)
		{
			Wr<s16>(G->weatherOld, w);
			Wr<s16>(G->weatherNew, w);
			Wr<s16>(G->weatherForced, w);
		}
	}
	else if (id >= CMD_WANTED)
	{
		u32 wanted = Wanted(ped);
		int level = std::min(id - CMD_WANTED, 6);
		s32 max = Rd<s32>(G->maxWantedLevel);
		if (max >= 0 && max <= 6)
			level = std::min(level, (int)max);
		if (wanted && level >= 0)
		{
			// the chaos SetWantedLevel gives that level; the game works out the stars from it
			Wr<s32>(wanted, G->wantedChaos[level]);
			Wr<s32>(wanted + G->wantedLevel, level);
			Log("wanted: %d stars (the story allows %d)", level, (int)max);
		}
	}
	else if (id >= CMD_HEALTH)
	{
		Wr<float>(ped + G->pedHealth, (float)(id - CMD_HEALTH));
	}
	else if (id == CMD_CHEAT_ARMOUR)
	{
		Wr<float>(ped + G->pedArmour, 100.0f);
	}
	else if (id == CMD_CHEAT_MONEY)
	{
		u32 money = PlayerInfo() + G->piMoney;
		Wr<s32>(money, Rd<s32>(money) + 250000);
	}
	else if (id >= CMD_RADIO)
	{
		int channel = id - CMD_RADIO;
		u32 vehicle = PedVehicle(ped);
		if (G->vehRadio && vehicle && channel >= 0 && channel <= 12)
		{
			// Do what the radio button does: the game counts the presses and, once its countdown runs out,
			// steps the car's station by that many (modulo the stations and off: 9 off in III and VC, 10 in LCS) and retunes the music itself.
			// Writing the station alone changes the number but not what plays.
			const int n = G->numStations + 1; // the stations and off
			int target = channel < G->numStations ? channel : G->numStations;
			int current = Rd<u8>(vehicle + G->vehRadio);
			current = current < G->numStations ? current : G->numStations;
			int presses = (target - current + n) % n;
			if (presses != 0)
			{
				if (G->retunePressesByte)
					Wr<u8>(G->retunePresses, (u8)presses);
				else
					Wr<s32>(G->retunePresses, presses);
				Wr<s32>(G->retuneCounter, RETUNE_DELAY);
			}
			Log("radio: station %d -> %d (%d presses)", current, target, presses);
		}
	}
	else if (id >= 0)
	{
		// a weapon type: choose the slot that holds it (slot 0 = fist), as the weapon buttons do
		for (int slot = 0; slot < G->numWeaponSlots; slot++)
		{
			s32 held = Rd<s32>(ped + G->pedWeapons + slot * G->weaponSize);
			if ((id == 0 && slot == 0) || (id != 0 && held == id && (!G->slotIsWeapon || slot == id)))
			{
				Wr<s8>(ped + G->pedChosenSlot, (s8)slot);
				Log("weapon: %d chosen (slot %d)", id, slot);
				return;
			}
		}
		Log("weapon: %d not carried", id);
	}
}

void WriteState(u32 ped)
{
	static s32 s[STATE_INTS];
	FillState(s, ped);
	if (++s_seq == 0)
		s_seq = 1;
	s[0] = (s32)STATE_MAGIC;
	s[1] = (s32)s_seq;
	s[STATE_INTS - 1] = (s32)s_seq;
	static bool told = false;
	if (WriteAtomic("state", s, sizeof(s)) && !told)
	{
		told = true;
		Log("first %s state.bin written", G->name);
	}
}

// The waypoint: a coordinate blip in the last radar slot, filled as CRadar::SetCoordBlip does
void SetWaypoint(bool active, float x, float y)
{
	const int slot = G->traceCount - 1;
	u32 traces = Traces();
	if (!traces)
		return;
	u32 a = traces + slot * G->traceSize;
	if (!active)
	{
		if (s_waypointSlot == slot)
		{
			if (G->packedTraces)
				Wr<u32>(a + 0x20, Rd32(a + 0x20) & ~(4u | (7u << 5)));
			else
			{
				Wr<u8>(a + G->trInUse, 0);
				Wr<u16>(a + G->trDisplay, 0);
			}
			s_waypointSlot = -1;
			Log("waypoint cleared");
		}
		return;
	}
	if (s_waypointSlot != slot && TraceInUse(a))
	{
		Log("waypoint: the last radar slot is in use, not set");
		return;
	}
	if (G->packedTraces)
	{
		// as CRadar::SetCoordBlip (Vice City Stories 0x114F00)
		Wr<u32>(a + 0x00, 5);
		Wr<u32>(a + 0x04, 4);
		Wr<s32>(a + 0x08, 0);
		Wr<float>(a + 0x10, x);
		Wr<float>(a + 0x14, y);
		Wr<float>(a + 0x18, 0.0f);
		Wr<float>(a + 0x1C, 0.0f);
		Wr<float>(a + 0x24, 1.0f);
		Wr<u8>(a + 0x28, 1);
		Wr<u8>(a + 0x29, 0);
		u16 index = Rd<u16>(a + 0x2A);
		Wr<u16>(a + 0x2A, (u16)(index > 0xFFFD ? 1 : index + 1));
		u32 f = Rd32(a + 0x20);
		f = ((f | 2u) & ~(1u | 8u | 16u | (7u << 5))) | (2u << 5); // blip only
		Wr<u32>(a + 0x20, f | 4u); // in use
		s_waypointSlot = slot;
		Log("waypoint at %.0f %.0f", x, y);
		return;
	}
	Wr<u32>(a + 0x00, 5);          // colour: magenta, the game's default for a coordinate blip
	Wr<u32>(a + 0x04, 4);          // type: coordinates
	Wr<s32>(a + 0x08, 0);          // no entity
	Wr<float>(a + 0x0C, x);        // 2D position
	Wr<float>(a + 0x10, y);
	if (G->trPos3D != 0x14)
		Wr<float>(a + 0x14, 0.0f); // the 2D position's z
	Wr<float>(a + G->trPos3D, x);  // 3D position
	Wr<float>(a + G->trPos3D + 4, y);
	Wr<float>(a + G->trPos3D + 8, 0.0f);
	Wr<u16>(a + G->trIndex, (u16)(Rd<u16>(a + G->trIndex) + 1)); // its unique number
	Wr<u8>(a + G->trDim, 1);       // dim
	if (G->trShortRange)
		Wr<u8>(a + G->trShortRange, 0); // not short range
	Wr<float>(a + G->trRadius, 1.0f);
	Wr<s16>(a + G->trScale, 1);
	Wr<u16>(a + G->trSprite, 0);   // no sprite: a square
	Wr<u16>(a + G->trDisplay, 2);  // blip only (no marker in the world)
	Wr<u8>(a + G->trInUse, 1);
	s_waypointSlot = slot;
	Log("waypoint at %.0f %.0f", x, y);
}

// The blips: the game's own icon numbers (the PDA draws them with the icons taken from the disc)
void WriteBlips()
{
	std::vector<s32> out(3);
	int count = 0;
	const u32 traces = Traces();
	for (int i = 0; traces && i < G->traceCount; i++)
	{
		u32 a = traces + i * G->traceSize;
		// the PDA draws its own waypoint
		if (!TraceInUse(a) || i == s_waypointSlot)
			continue;
		u32 w0 = Rd32(a), w1 = Rd32(a + 4);
		s32 handle = Rd<s32>(a + 8);
		u16 display = TraceDisplay(a), sprite = TraceSprite(a);
		if (!s_tracesLogged)
			Log("trace %d: %08x %08x handle %d 2d %.0f %.0f 3d %.0f %.0f %.0f display %u sprite %u", i, w0, w1, handle,
				RdF(a + 0x0C), RdF(a + 0x10), RdF(a + 0x14), RdF(a + 0x18), RdF(a + 0x1C), display, sprite);
		if (display == 0)
			continue;
		// the type is the small number of the two first words (car 1, char 2, object 3, coords 4, contact 5)
		u32 type = (w1 >= 1 && w1 <= 6) ? w1 : w0;
		u32 colour = (type == w1) ? w0 : w1;
		const u32 at2D = G->packedTraces ? 0x10 : 0x0C;
		Vec pos{RdF(a + at2D), RdF(a + at2D + 4), 0.0f};
		u32 ent = 0;
		if (type == 1)
			ent = PoolAt(G->poolVehicles, G->vehicleSize, handle);
		else if (type == 2)
			ent = PoolAt(G->poolPeds, G->pedSize, handle);
		else if (type == 3)
			ent = PoolAt(G->poolObjects, G->objectSize, handle);
		if (type >= 1 && type <= 3)
		{
			if (!ent)
				continue;
			pos = RdVec(ent + ENT_POS);
		}
		const float h = G->worldHalf;
		if (!(pos.x > -h && pos.x < h && pos.y > -h && pos.y < h))
			continue;
		out.push_back(sprite);
		out.push_back((s32)colour);
		out.push_back((s32)type);
		out.push_back(FloatBits(pos.x));
		out.push_back(FloatBits(pos.y));
		count++;
	}
	s_tracesLogged = true;
	std::vector<s32> body(out.begin() + 3, out.end());
	if (count == s_blipPrevCount && body == s_blipPrev)
		return;
	s_blipPrevCount = count;
	s_blipPrev = body;
	out[0] = (s32)BLIPS_MAGIC;
	out[1] = (s32)++s_blipCounter;
	out[2] = count;
	WriteAtomic("blips", out.data(), out.size() * sizeof(s32));
}

// hud.bin: the PDA shows the HUD itself, so the game's (with its radar) is switched off; 1 is its normal value
void ReadHud()
{
	int hide = 0;
	if (FILE* f = std::fopen(PDA_DIR "hud.bin", "rb"))
	{
		s32 v[3] = {0, 1, 100};
		size_t n = std::fread(v, sizeof(s32), 3, f);
		std::fclose(f);
		if (n >= 2 && (u32)v[0] == HUD_MAGIC)
			hide = v[1] == 0;
	}
	if (hide != s_hudHide)
	{
		s_hudHide = hide;
		Log("%s: game HUD and radar %s", G->name, hide ? "hidden (the app shows them)" : "shown");
		if (!hide)
			SetHudDraw(1);
	}
}

// Every frame while hidden (a new game or a reload sets it back to 1, and the menu opens and closes at any time):
// off in play, on while Vice City's pause menu is up so its map keeps its blips.
// Vice City Stories: the Audio menu's station logos (radio_1..9) come in a packed block the app cannot read from the
// disc. While the pause menu is up they are in memory: the first time, their pictures (Leeds rasters: 64x64, 8-bit,
// pixels then palette) go to radio_logos.bin for the app. "VSRL", count, then per logo: station, width, height,
// depth (u32 each) and the raster's bytes.
void CopyRadioLogos()
{
	static bool done = false;
	if (done || (G != &VCS_VERSIONS[0] && G != &VCS_VERSIONS[1]) || s_frame % 60 != 11 || !Rd<u8>(G->menuActive))
		return;
	std::vector<u8> out;
	auto put = [&out](u32 v) { out.insert(out.end(), (u8*)&v, (u8*)&v + 4); };
	put(0x4C525356); // "VSRL"
	put(0);
	int found = 0, seen = 0;
	const u8* ram = eeMem->Main;
	for (u32 a = 0x00500010; a + 16 < sizeof(eeMem->Main) && seen < 9; a += 4)
	{
		if (std::memcmp(ram + a, "radio_", 6) != 0 || ram[a + 6] < '1' || ram[a + 6] > '9' || ram[a + 7] != 0)
			continue;
		u32 r = Rd32(a - 16);
		if (!IsRamPtr(r))
			continue;
		u32 data = Rd32(r + 8), fl = Rd32(r + 12);
		u32 w = 1u << (fl & 63), h = 1u << ((fl >> 6) & 63), d = (fl >> 12) & 63;
		if ((d != 4 && d != 8) || w > 256 || h > 256 || !IsRamPtr(data))
			continue;
		u32 bytes = w * h * d / 8 + (d == 8 ? 1024 : 64);
		if (data + bytes > sizeof(eeMem->Main))
			continue;
		put((u32)(ram[a + 6] - '1'));
		put(w);
		put(h);
		put(d);
		out.insert(out.end(), ram + data, ram + data + bytes);
		found++;
		seen++;
	}
	if (found < 9)
		return; // not loaded yet (the menu's textures come once it is up)
	std::memcpy(&out[4], &found, 4);
	if (WriteAtomic("radio_logos", out.data(), out.size()))
	{
		done = true;
		Log("Vice City Stories: %d radio logos copied from the menu", found);
	}
}

void ApplyHud()
{
	if (s_hudHide == 1)
		SetHudDraw((G->menuActive && Rd<u8>(G->menuActive)) ? 1 : 0);
}

void OnVSync()
{
	if (!s_enabled)
	{
		if (s_folderChecked && s_frame - s_lastFolderCheck < 180)
			return;
		s_folderChecked = true;
		s_lastFolderCheck = s_frame;
		if (!CheckFolder())
			return;
		Log("%s PS2 (%s)", G->name, G->serial);
	}
	StepPad();
	u32 ped = PlayerPed();
	const bool playerReady = ped && (G->wantedInline || IsRamPtr(Rd32(ped + G->pedWanted)));
	StepTurbo(playerReady, true);
	if (!playerReady)
		return;
	if (s_pdaOff < 0)
		s_pdaOff = access(PDA_DIR "ps2_pda_off", F_OK) == 0;
	if (s_pdaOff)
	{
		// the PDA is off: the game's own HUD comes back if the PDA had hidden it
		if (s_hudHide == 1)
		{
			s_hudHide = 0;
			SetHudDraw(1);
			Log("%s: PDA off in the launcher, game HUD shown", G->name);
		}
		return;
	}
	ApplyHud();
	CopyRadioLogos();
	if (s_frame % 3 == 0)
	{
		WriteState(ped);
		ReadInbox(ped, true);
	}
	if (s_frame % 6 == 1)
	{
		WriteBlips();
		ReadHud();
	}
}
} // namespace vc

void Reset()
{
	ResetView();
	// a new program (the boot ELF hands over to the game's): back to normal speed, the next frame decides again
	StopTurbo();
	s_loadingFrames = 0;
	s_lastReadFrame = 0;
	s_lastCardFrame = 0;
	s_turboAllowed = -1;
	s_game = Game::Unknown;
	s_crc = 0;
	s_enabled = false;
	s_pdaOff = -1;
	s_folderChecked = false;
	s_inboxSeeded = false;
	s_gangRow = 0;
	s_gangLastHidden = -1;
	s_gwRaw = -1;
	s_warWritten = false;
	s_blipPrevCount = -1;
	s_hudHide = -1;
	s_waypointSlot = -1;
	s_padSteps.clear();
	s_padFramesLeft = 0;
	s_zones.clear();
	vc::s_game = Game::Unknown;
	vc::s_crc = 0;
	vc::G = nullptr;
	vc::s_tracesLogged = false;
	vc::s_waypointSlot = -1;
}

void OnVSync()
{
	s_frame++;
	if (!IsOurGame())
	{
		if (vc::IsIt())
			vc::OnVSync();
		return;
	}
	if (!s_enabled)
	{
		// the app may create the folder while the game runs: look again every few seconds
		if (s_folderChecked && s_frame - s_lastFolderCheck < 180)
			return;
		s_folderChecked = true;
		s_lastFolderCheck = s_frame;
		if (!CheckFolder())
			return;
	}

	StepPad();

	u32 ped = PlayerPed();
	const bool playerReady = ped && IsRamPtr(Rd32(ped + PED_PLAYER_DATA));
	StepTurbo(playerReady);
	if (!playerReady)
		return;
	StepView(s_frame, ped);

	if (s_pdaOff < 0)
		s_pdaOff = access(PDA_DIR "ps2_pda_off", F_OK) == 0;
	if (s_pdaOff)
	{
		// the PDA is off: the game's own HUD and radar come back (the player's values, if the PDA had hidden them)
		if (s_hudHide != 0)
		{
			s_hudHide = 0;
			ApplyHud(false);
			Log("PDA off in the launcher: game HUD and radar shown, no data written");
		}
		return;
	}

	// the zones are static once the game has loaded: read them again now and then in case of a reload
	if (s_zones.empty() || s_frame % 600 == 0)
		LoadZones();

	if (s_frame % 3 == 0)
	{
		WriteState(ped);
		ScanGangRow();
		ReadInbox(ped);
	}
	if (s_frame % 6 == 1)
	{
		WriteBlips();
		ReadHud();
		CheckRestartFlag();
	}
	if (s_frame % 12 == 2)
		WriteMovers();
	if (s_frame % 30 == 4)
		WriteGangWar();
}
} // namespace SACompanion
