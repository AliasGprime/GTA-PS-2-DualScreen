// The PDA's bridge for the PSP versions of the Stories games, in PPSSPP's process.
//
// PPSSPP stays upstream's: this library finds it at run time (dlopen of the already loaded libppsspp_jni.so) and
// reads the emulated PSP's memory through the symbols it exports (Memory::base, PSP_IsInited). A thread polls; the
// files it reads and writes are the PS2 bridge's, in /storage/emulated/0/PDA.
//
// Liberty City Stories (Europe v3.00, ULES-00151): state.bin, blips.bin, the HUD switch (hud.bin), the commands and the
// waypoint (pda_in.bin), the cheats (typed on the PSP's buttons), as the PS2 bridge does for the PS2 version (pcsx2/SACompanion.cpp, vc::LCS_DEF). The game is
// built alike on both: the structures are the same, only the global addresses differ (work notes: lcs_psp/notes.md).
//
// Both games: fast loading (PPSSPP unlimited until the player is in the world), the PS2 bridge's setting.
//
// For finding addresses: a memory dump on request (PDA/psp_dump -> PDA/psp_ram.bin, the PSP's user memory) and a
// write (PDA/psp_poke).

#include <android/log.h>
#include <dlfcn.h>
#include <jni.h>

#include <algorithm>
#include <atomic>
#include <cctype>
#include <cmath>
#include <cstdarg>
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <ctime>
#include <string>
#include <cstring>
#include <thread>
#include <vector>
#include <sys/stat.h>
#include <unistd.h>

namespace
{
constexpr const char* TAG = "PspBridge";
constexpr const char* DIR = "/storage/emulated/0/PDA";

// The PSP's user memory: 24 MB from 0x08800000 (the kernel's 8 MB below it)
constexpr uint32_t USER_BASE = 0x08800000;
constexpr uint32_t USER_SIZE = 0x01800000;

uint8_t** s_base = nullptr;   // Memory::base: the PSP's address space, mapped by PPSSPP
bool (*s_inited)() = nullptr; // PSP_IsInited: a game is loaded
// Memory::Read_Instruction(address, resolveReplacements): the game's instruction at an address. PPSSPP's JIT puts its
// own marker (0x68xxxxxx) over the first instruction of each block it compiles; this gives the original back. Its
// Opcode (one u32) comes back in a register, as a u32 would.
uint32_t (*s_readInstruction)(uint32_t, bool) = nullptr;
// __CtrlUpdateButtons(bitsToSet, bitsToClear): the PSP's buttons, as PPSSPP's own input sets them
void (*s_ctrlUpdateButtons)(uint32_t, uint32_t) = nullptr;
// PSP_CoreParameter().fastForward: PPSSPP runs unlimited while it is set (its fast-forward key)
constexpr size_t CORE_FAST_FORWARD = 0xB8;
constexpr size_t CORE_FPS_LIMIT = 0xBC;
volatile bool* s_fastForward = nullptr;
constexpr uint32_t EMUHACK_MASK = 0xFC000000;
constexpr uint32_t EMUHACK = 0x68000000;
std::atomic<bool> s_running{false};

void Log(const char* fmt, ...)
{
	char msg[512];
	va_list ap;
	va_start(ap, fmt);
	vsnprintf(msg, sizeof(msg), fmt, ap);
	va_end(ap);
	__android_log_print(ANDROID_LOG_INFO, TAG, "%s", msg);
	if (FILE* f = fopen((std::string(DIR) + "/pda_log.txt").c_str(), "a"))
	{
		time_t t = time(nullptr);
		char when[32];
		strftime(when, sizeof(when), "%H:%M:%S", localtime(&t));
		fprintf(f, "[psp] %s %s\n", when, msg);
		fclose(f);
	}
}

bool Exists(const char* name)
{
	return access((std::string(DIR) + "/" + name).c_str(), F_OK) == 0;
}

void Remove(const char* name)
{
	unlink((std::string(DIR) + "/" + name).c_str());
}

// PPSSPP's symbols, once its library is loaded (the activity loads it after this library)
bool Resolve()
{
	void* h = dlopen("libppsspp_jni.so", RTLD_NOW | RTLD_NOLOAD);
	if (!h)
		return false;
	s_base = reinterpret_cast<uint8_t**>(dlsym(h, "_ZN6Memory4baseE"));
	s_inited = reinterpret_cast<bool (*)()>(dlsym(h, "_Z12PSP_IsInitedv"));
	s_readInstruction = reinterpret_cast<uint32_t (*)(uint32_t, bool)>(dlsym(h, "_ZN6Memory16Read_InstructionEjb"));
	s_ctrlUpdateButtons = reinterpret_cast<void (*)(uint32_t, uint32_t)>(dlsym(h, "_Z19__CtrlUpdateButtonsjj"));
	// CoreParameter::fastForward and fpsLimit (PPSSPP v1.20.4's Core/CoreParameter.h, built with this NDK): the
	// fast-forward key's flag. Checked: a bool, and the limit one of FPSLimit's 4 values.
	if (auto* core = static_cast<uint8_t*>(dlsym(h, "g_CoreParameter")))
	{
		const int32_t limit = *reinterpret_cast<int32_t*>(core + CORE_FPS_LIMIT);
		if (core[CORE_FAST_FORWARD] <= 1 && limit >= 0 && limit <= 3)
			s_fastForward = reinterpret_cast<bool*>(core + CORE_FAST_FORWARD);
		else
			Log("PPSSPP's CoreParameter is not as expected: no fast loading");
	}
	if (!s_base || !s_inited)
	{
		Log("PPSSPP found, but not its symbols (base %p, inited %p)", s_base, s_inited);
		return false;
	}
	Log("PPSSPP found: memory at %p", *s_base);
	return true;
}

const uint8_t* Ptr(uint32_t addr)
{
	return *s_base ? *s_base + addr : nullptr;
}

void Dump(const char* name = "psp_ram.bin")
{
	const std::string path = std::string(DIR) + "/" + name;
	const uint8_t* p = Ptr(USER_BASE);
	FILE* f = p ? fopen(path.c_str(), "wb") : nullptr;
	if (!f)
	{
		Log("dump: cannot write %s", path.c_str());
		return;
	}
	// a copy, with the JIT's markers replaced by the game's instructions
	std::vector<uint32_t> words(USER_SIZE / 4);
	memcpy(words.data(), p, USER_SIZE);
	int restored = 0;
	if (s_readInstruction)
		for (size_t i = 0; i < words.size(); i++)
			if ((words[i] & EMUHACK_MASK) == EMUHACK)
			{
				words[i] = s_readInstruction(USER_BASE + uint32_t(i) * 4, true);
				restored++;
			}
	const size_t n = fwrite(words.data(), 1, USER_SIZE, f);
	fclose(f);
	Log("dump: %zu bytes from 0x%08X to %s (%d JIT markers restored)", n, USER_BASE, path.c_str(), restored);
}

// For finding addresses: PDA/psp_poke holds "address value [size]" (hex address, decimal value, size 1, 2 or 4 bytes,
// 1 by default); the value is written once and the file removed
void Poke()
{
	const std::string path = std::string(DIR) + "/psp_poke";
	FILE* f = fopen(path.c_str(), "r");
	if (!f)
		return;
	unsigned addr = 0;
	long value = 0;
	int size = 1;
	const int n = fscanf(f, "%x %ld %d", &addr, &value, &size);
	fclose(f);
	unlink(path.c_str());
	if (n < 2 || addr < USER_BASE || addr >= USER_BASE + USER_SIZE || (size != 1 && size != 2 && size != 4))
	{
		Log("poke: bad request");
		return;
	}
	uint8_t* p = *s_base + addr;
	if (size == 1)
		*p = uint8_t(value);
	else if (size == 2)
		memcpy(p, &value, 2);
	else
		memcpy(p, &value, 4);
	Log("poke: %ld (%d bytes) at 0x%08X", value, size, addr);
}


// ---- Liberty City Stories PSP ----
using s8 = int8_t;
using u8 = uint8_t;
using s16 = int16_t;
using u16 = uint16_t;
using s32 = int32_t;
using u32 = uint32_t;

template <typename T>
T Rd(u32 a)
{
	T v;
	memcpy(&v, *s_base + a, sizeof(T));
	return v;
}
template <typename T>
void Wr(u32 a, T v)
{
	memcpy(*s_base + a, &v, sizeof(T));
}
u32 Rd32(u32 a) { return Rd<u32>(a); }
float RdF(u32 a) { return Rd<float>(a); }
bool IsRamPtr(u32 a) { return a >= USER_BASE && a < USER_BASE + USER_SIZE - 0x1000; }
s32 FloatBits(float f)
{
	s32 v;
	memcpy(&v, &f, 4);
	return v;
}
float BitsFloat(s32 v)
{
	float f;
	memcpy(&f, &v, 4);
	return f;
}

struct CodeWord
{
	u32 addr, value;
};

// ---- cheats: typed on the PSP's buttons, as a player does ----
// The codes for the words the app sends: Liberty City Stories' PS2 codes with L / R for L1 / R1 (the PS2 port kept the
// PSP's codes, on one pair of shoulder buttons)
struct CheatCode
{
	const char* word;
	const char* buttons;
};
constexpr CheatCode LCS_CHEATS[] = {
	{"LCHEALTH", "L R X L R S L R"},
	{"LCARMOUR", "L R O L R X L R"},
	{"LCMONEY", "L R T L R O L R"},
	{"LCWEAPONS1", "UP S S DOWN LEFT S S RIGHT"},
	{"LCWEAPONS2", "UP O O DOWN LEFT O O RIGHT"},
	{"LCWEAPONS3", "UP X X DOWN LEFT X X RIGHT"},
	{"LCWANTEDUP", "L R S L R T L R"},
	{"LCWANTEDDOWN", "L L T R R X S O"},
	{"LCTANK", "L L LEFT L L RIGHT T O"},
};

// Vice City Stories: its PS2 codes too (the game's table, read for the PS2 bridge), with L / R
constexpr CheatCode VCS_CHEATS[] = {
	{"VSHEALTH", "UP DOWN LEFT RIGHT O O L R"},
	{"VSARMOUR", "UP DOWN LEFT RIGHT S S L R"},
	{"VSMONEY", "UP DOWN LEFT RIGHT X X L R"},
	{"VSWEAPONS1", "LEFT RIGHT X UP DOWN S LEFT RIGHT"},
	{"VSWEAPONS2", "LEFT RIGHT S UP DOWN T LEFT RIGHT"},
	{"VSWEAPONS3", "LEFT RIGHT T UP DOWN O LEFT RIGHT"},
	{"VSWANTEDUP", "UP RIGHT S S DOWN LEFT O O"},
	{"VSWANTEDDOWN", "UP RIGHT T T DOWN LEFT X X"},
	{"VSTANK", "UP L DOWN R LEFT L RIGHT R"},
};

// The addresses, named as the PS2 bridge's table (vc::Def); the offsets inside the structures are the PS2 version's,
// except in CPlayerPed past 0x7F0, 0x20 bytes further on PSP
struct Def
{
	const char* name;
	CodeWord signature[2];
	u32 players, playerInfoSize, playerInFocus, piMoney;
	u32 pedHealth, pedArmour, pedVehicle, pedInVehicle;
	u32 pedWeapons, weaponSize;
	int numWeaponSlots;
	s32 maxWeaponType;
	u32 pedActiveSlot, pedChosenSlot;
	u32 pedWanted, wantedLevel; // the CWanted is inside the ped
	s32 wantedChaos[7];
	u32 maxWantedLevel;
	u32 clockHours, clockMinutes;
	u32 poolPeds, poolVehicles, poolObjects;
	u32 pedSize, vehicleSize, objectSize;
	u32 vehRadio;
	int numStations;
	u32 retunePresses, retuneCounter;
	u32 weatherOld, weatherNew, weatherForced;
	s16 maxWeather;
	u32 traces;
	int traceCount;
	u32 traceSize;
	u32 trIndex, trDim, trInUse, trShortRange, trRadius, trScale, trDisplay, trSprite, trPos3D;
	u32 hudDraw, menuActive;
	float worldHalf;
	// Vice City Stories: the traces are inside CRadar's object, reached through a pointer (traces is then their offset);
	// a trace's flags are bits of the word at + 0x20 (bit 2 in use, bits 5-7 display), the sprite a byte at + 0x29,
	// the position a vector at + 0x10 (as the PS2 version)
	u32 tracesPtr = 0;
	bool packedTraces = false;
	// Vice City Stories: the HUD's draw flag (a byte) is inside CHud's object, reached through a pointer
	u32 hudDrawPtr = 0;
	// Vice City Stories: no in-vehicle byte; the ped's state (s32) says it, as FindPlayerVehicle tests
	u32 pedState = 0;
	s32 vehicleStates[8] = {};
	// the cheat words of this game and their PSP codes
	const struct CheatCode* cheats = nullptr;
	int numCheats = 0;
	// Vice City Stories: CUserDisplay::Pager (s16 letters shown, then its 8 messages: the first one's text pointer
	// is set while a message is on the pager). The HUD's flag hides the pager's text too.
	u32 pager = 0;
};

constexpr Def LCS_PSP = {
	"Liberty City Stories PSP",
	{{0x0883C4D4, 0x90C7E228}, {0x0883C4E4, 0x28E70018}}, // CClock::Update: lbu a3, ms_nGameClockHours; slti a3, a3, 24
	0x08B89B90, 0x170, 0x08B5E1EC, 0x0BC,
	0x4B8, 0x4BC, 0x534, 0x538,
	0x594, 0x1C,
	10,
	36,
	0x6B8, 0xB84, // the chosen slot: 0x20 further than on PS2 (read beside the active slot, as ProcessWeaponSwitch)
	0x810, 0x20,  // the CWanted inside the ped, 0x20 further than on PS2 (+0 chaos, +0x20 the stars: CWanted::UpdateWantedLevel 0x08ACD08C)
	{0, 70, 200, 570, 1220, 2420, 4820}, // CWanted::SetWantedLevel (0x08ACD41C)
	0x08B58C1C,
	0x08B5E228, 0x08B5E229,
	0x08B4C5BC, 0x08B4C5C0, 0x08B4C5CC,
	0xCD0, 0x780, 0x220,
	0x2A0, 10,
	0x08B35150, 0x08B656E0, // the presses (added to the car's station at 0x088BBE74), the countdown the button sets to 9
	0x08B5E504, 0x08B5E506, 0x08B5E588, // ForceWeatherNow 0x088B2110
	4,
	0x08E4AAA0, 75, 0x50, // CRadar::SetCoordBlip (the free slot loop 0x089680B4)
	0x30, 0x32, 0x33, 0x34, 0x38, 0x3C, 0x3E, 0x40, 0x20,
	0x08B5E294, // CHud's draw flag
	0x08B5E578, // the player's pause (the menu)
	2600.0f,
	0, false, 0, 0, {},
	LCS_CHEATS, int(sizeof(LCS_CHEATS) / sizeof(LCS_CHEATS[0])),
};

// Vice City Stories PSP (Europe, ULES-00502): the globals are reached through gp (0x08BB2120); the structures are the
// PS2 version's (SLUS-21590), except in CPlayerPed past 0x800, 0x10 bytes nearer on PSP, and the radar's and HUD's
// objects (work/vcs_psp/notes.md)
constexpr Def VCS_PSP = {
	"Vice City Stories PSP",
	{{0x08941D44, 0x93841E01}, {0x08941D7C, 0x28840018}}, // CClock::Update: lbu a0, ms_nGameClockMinutes(gp); slti a0, a0, 24
	0x08BDE870, 0x160, 0x08BB3FB8, 0x0AC,
	0x4E4, 0x4E8, 0x480, 0, // in a vehicle by the ped's state (pedState below)
	0x578, 0x1C,
	10,
	39, // its own weapon numbers (0-39), as the PS2 version
	0x789, 0xCB8, // the chosen slot: 0x10 nearer than on PS2
	0x8F0, 0x20,  // the CWanted inside the ped (+0 chaos, +0x20 the stars), 0x10 nearer than on PS2
	{0, 60, 200, 570, 1220, 2420, 4820}, // CWanted::SetWantedLevel (0x08AB4014)
	0x08BB1808,
	0x08BB3F20, 0x08BB3F21, // CClock::Update 0x08941D08
	0x08BAE2B8, 0x08BAE2BC, 0x08BAE2C8,
	0xD10, 0x820, 0x220,
	0x2B7, 9, // stations 0-8, 9 off (the retune wraps at 10, 0x08889A58)
	0x08BABBC0, 0x08BB38B8, // the presses (added to the car's station at 0x08889A4C), the countdown the button sets to 18
	0x08BB41D8, 0x08BB41E0, 0x08BB496C, // as the save's load (0x08AB6DEC)
	4,
	0x270, 75, 0x30, // CRadar's object + 0x270 (its flags at + 0x290 in the blip loop 0x08A3F388)
	0x2A, 0, 0, 0, 0x24, 0x28, 0, 0x29, 0x10,
	0x2428, // through hudDrawPtr (the getter 0x089BAEE4, read before the radar is drawn, 0x0880D5B0)
	0x08BB41E8, // 1 while the pause menu is up
	2600.0f,
	0x08BB381C, true,
	0x08BB3818,
	0x8B4, {50, 51, 55, 57, 58, 60, 63, 69},
	VCS_CHEATS, int(sizeof(VCS_CHEATS) / sizeof(VCS_CHEATS[0])),
	0x08C726C8, // the pager (6 references in the code, e.g. 0x08953BF4)
};

const Def* G = nullptr;

constexpr u32 STATE_MAGIC = 0x31414450u;   // "PDA1"
constexpr u32 INBOX_MAGIC = 0x31494450u;   // "PDI1"
constexpr u32 BLIPS_MAGIC = 0x31424450u;   // "PDB1"
constexpr u32 HUD_MAGIC = 0x31484450u;     // "PDH1"
constexpr int STATE_INTS = 75;
constexpr int INBOX_INTS = 17;
constexpr int MAX_LISTED_WEAPONS = 13;
constexpr int CMD_RADIO = 1000;
constexpr int CMD_CHEAT_ARMOUR = 2001;
constexpr int CMD_CHEAT_MONEY = 2002;
constexpr int CMD_HEALTH = 3000;
constexpr int CMD_WANTED = 4000;
constexpr int CMD_WEATHER = 5000;
constexpr int CMD_HOUR = 6000;
constexpr int CMD_DETONATE = 7000;
constexpr u32 ENT_FORWARD = 0x010;
constexpr u32 ENT_POS = 0x030;
constexpr s32 RETUNE_DELAY = 8;

u32 s_seq = 0;
u32 s_blipCounter = 0;
int s_blipPrevCount = -1;
std::vector<s32> s_blipPrev;
int s_waypointSlot = -1;
int s_hudHide = -1;
int s_pdaOff = -1;
bool s_inboxSeeded = false;
s32 s_lastCmdSeq = 0, s_lastCheatSeq = 0, s_lastWpSeq = 0;
time_t s_inMtime = 0;
long s_inNsec = 0;
off_t s_inSize = -1;

bool WriteAtomic(const char* name, const void* data, size_t bytes)
{
	const std::string tmp = std::string(DIR) + "/" + name + ".tmp", fin = std::string(DIR) + "/" + name + ".bin";
	FILE* f = fopen(tmp.c_str(), "wb");
	if (!f)
		return false;
	const size_t wrote = fwrite(data, 1, bytes, f);
	fclose(f);
	return wrote == bytes && rename(tmp.c_str(), fin.c_str()) == 0;
}

// The game's instruction, through PPSSPP (its JIT marks the blocks it compiled)
u32 Instruction(u32 a) { return s_readInstruction ? s_readInstruction(a, true) : Rd32(a); }

const Def* Detect()
{
	for (const Def* d : {&LCS_PSP, &VCS_PSP})
		if (Instruction(d->signature[0].addr) == d->signature[0].value && Instruction(d->signature[1].addr) == d->signature[1].value)
			return d;
	return nullptr;
}

u32 PlayerInfo() { return G->players + Rd<u8>(G->playerInFocus) * G->playerInfoSize; }
u32 PlayerPed()
{
	const u32 ped = Rd32(PlayerInfo());
	return IsRamPtr(ped) ? ped : 0;
}
u32 Wanted(u32 ped) { return ped + G->pedWanted; }
u32 PedVehicle(u32 ped)
{
	bool in;
	if (G->pedState)
	{
		const s32 st = Rd<s32>(ped + G->pedState);
		in = st != 0 && std::find(std::begin(G->vehicleStates), std::end(G->vehicleStates), st) != std::end(G->vehicleStates);
	}
	else
		in = Rd<u8>(ped + G->pedInVehicle) != 0;
	const u32 v = in ? Rd32(ped + G->pedVehicle) : 0;
	return IsRamPtr(v) ? v : 0;
}

// the first radar trace, or 0 while the radar has none
u32 Traces()
{
	if (!G->tracesPtr)
		return G->traces;
	const u32 p = Rd32(G->tracesPtr);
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
	const u32 p = Rd32(G->hudDrawPtr);
	if (IsRamPtr(p))
		Wr<u8>(p + G->hudDraw, (u8)on);
}

u32 PoolAt(u32 poolPtrAddr, u32 elemSize, s32 handle)
{
	const u32 pool = Rd32(poolPtrAddr);
	if (!IsRamPtr(pool) || handle < 0)
		return 0;
	const u32 objects = Rd32(pool), flags = Rd32(pool + 4);
	const s32 size = Rd<s32>(pool + 8), index = handle >> 8;
	if (!IsRamPtr(objects) || !IsRamPtr(flags) || index >= size)
		return 0;
	if (Rd<u8>(flags + index) != (u8)(handle & 0xFF))
		return 0;
	return objects + (u32)index * elemSize;
}

void FillState(s32* s, u32 ped)
{
	memset(s, 0, STATE_INTS * sizeof(s32));
	const u32 vehicle = PedVehicle(ped);
	s[2] = FloatBits(RdF(ped + ENT_POS));
	s[3] = FloatBits(RdF(ped + ENT_POS + 4));
	s[4] = FloatBits(RdF(ped + ENT_POS + 8));
	const u32 e = vehicle ? vehicle : ped;
	float heading = std::atan2(-RdF(e + ENT_FORWARD), RdF(e + ENT_FORWARD + 4)) * 180.0f / 3.14159265f;
	if (heading < 0.0f)
		heading += 360.0f;
	s[5] = FloatBits(360.0f - heading);
	s[6] = (s32)RdF(ped + G->pedHealth);
	s[7] = (s32)RdF(ped + G->pedArmour);
	s[8] = Rd<s32>(PlayerInfo() + G->piMoney);
	s[9] = Rd<s32>(Wanted(ped) + G->wantedLevel);
	const s8 slot = Rd<s8>(ped + G->pedActiveSlot);
	if (slot >= 0 && slot < G->numWeaponSlots)
		s[10] = Rd<s32>(ped + G->pedWeapons + slot * G->weaponSize);
	s[11] = vehicle ? 1 : 0;
	s[12] = Rd<u8>(G->clockHours);
	s[13] = Rd<u8>(G->clockMinutes);
	int listed = 0;
	for (int w = 0; w < G->numWeaponSlots && listed < MAX_LISTED_WEAPONS; w++)
	{
		const u32 a = ped + G->pedWeapons + w * G->weaponSize;
		const s32 type = Rd<s32>(a);
		if (type <= 0 || type > G->maxWeaponType)
			continue;
		const s32 total = Rd<s32>(a + 0xC), clip = Rd<s32>(a + 8);
		s32* d = &s[22 + listed * 3];
		d[0] = type;
		d[1] = total > 0 ? total : 0;
		d[2] = clip >= 0 ? clip : -1;
		listed++;
	}
	s[21] = listed;
	s[67] = FloatBits(100 * 5.69f);
	const u8 station = vehicle ? Rd<u8>(vehicle + G->vehRadio) : 0xFF;
	s[69] = station < G->numStations ? station : 12;
	const s16 weather = Rd<s16>(G->weatherNew);
	s[14] = (weather >= 0 && weather <= G->maxWeather) ? weather : 0;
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

void WriteBlips()
{
	std::vector<s32> out(3);
	int count = 0;
	const u32 traces = Traces();
	for (int i = 0; traces && i < G->traceCount; i++)
	{
		const u32 a = traces + i * G->traceSize;
		if (!TraceInUse(a) || i == s_waypointSlot)
			continue;
		const u32 w0 = Rd32(a), w1 = Rd32(a + 4);
		const s32 handle = Rd<s32>(a + 8);
		const u16 display = TraceDisplay(a), sprite = TraceSprite(a);
		if (display == 0)
			continue;
		const u32 type = (w1 >= 1 && w1 <= 6) ? w1 : w0;
		const u32 colour = (type == w1) ? w0 : w1;
		const u32 at2D = G->packedTraces ? 0x10 : 0x0C;
		float x = RdF(a + at2D), y = RdF(a + at2D + 4);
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
			x = RdF(ent + ENT_POS);
			y = RdF(ent + ENT_POS + 4);
		}
		const float h = G->worldHalf;
		if (!(x > -h && x < h && y > -h && y < h))
			continue;
		out.push_back(sprite);
		out.push_back((s32)colour);
		out.push_back((s32)type);
		out.push_back(FloatBits(x));
		out.push_back(FloatBits(y));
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

// The waypoint: a coordinate blip in the last radar slot, filled as CRadar::SetCoordBlip does
void SetWaypoint(bool active, float x, float y)
{
	const int slot = G->traceCount - 1;
	const u32 traces = Traces();
	if (!traces)
		return;
	const u32 a = traces + slot * G->traceSize;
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
		// as CRadar::SetCoordBlip (the PS2 version's, 0x114F00)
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
		const u16 index = Rd<u16>(a + 0x2A);
		Wr<u16>(a + 0x2A, (u16)(index > 0xFFFD ? 1 : index + 1));
		u32 f = Rd32(a + 0x20);
		f = ((f | 2u) & ~(1u | 8u | 16u | (7u << 5))) | (2u << 5); // blip only
		Wr<u32>(a + 0x20, f | 4u);                                  // in use
		s_waypointSlot = slot;
		Log("waypoint at %.0f %.0f", x, y);
		return;
	}
	Wr<u32>(a + 0x00, 5);
	Wr<u32>(a + 0x04, 4);
	Wr<s32>(a + 0x08, 0);
	Wr<float>(a + 0x0C, x);
	Wr<float>(a + 0x10, y);
	Wr<float>(a + 0x14, 0.0f);
	Wr<float>(a + G->trPos3D, x);
	Wr<float>(a + G->trPos3D + 4, y);
	Wr<float>(a + G->trPos3D + 8, 0.0f);
	Wr<u16>(a + G->trIndex, (u16)(Rd<u16>(a + G->trIndex) + 1));
	Wr<u8>(a + G->trDim, 1);
	Wr<u8>(a + G->trShortRange, 0);
	Wr<float>(a + G->trRadius, 1.0f);
	Wr<s16>(a + G->trScale, 1);
	Wr<u16>(a + G->trSprite, 0);
	Wr<u16>(a + G->trDisplay, 2);
	Wr<u8>(a + G->trInUse, 1);
	s_waypointSlot = slot;
	Log("waypoint at %.0f %.0f", x, y);
}

void RunCommand(u32 ped, int id)
{
	if (id >= CMD_DETONATE)
	{
	}
	else if (id >= CMD_HOUR)
	{
		Wr<u8>(G->clockHours, (u8)((id - CMD_HOUR) % 24));
		Wr<u8>(G->clockMinutes, 0);
	}
	else if (id >= CMD_WEATHER)
	{
		const s16 w = (s16)(id - CMD_WEATHER);
		if (w >= 0 && w <= G->maxWeather)
		{
			Wr<s16>(G->weatherOld, w);
			Wr<s16>(G->weatherNew, w);
			Wr<s16>(G->weatherForced, w);
		}
	}
	else if (id >= CMD_WANTED)
	{
		int level = std::min(id - CMD_WANTED, 6);
		const s32 max = Rd<s32>(G->maxWantedLevel);
		if (max >= 0 && max <= 6)
			level = std::min(level, (int)max);
		if (level >= 0)
		{
			Wr<s32>(Wanted(ped), G->wantedChaos[level]);
			Wr<s32>(Wanted(ped) + G->wantedLevel, level);
			Log("wanted: %d stars (the story allows %d)", level, (int)max);
		}
	}
	else if (id >= CMD_HEALTH)
		Wr<float>(ped + G->pedHealth, (float)(id - CMD_HEALTH));
	else if (id == CMD_CHEAT_ARMOUR)
		Wr<float>(ped + G->pedArmour, 100.0f);
	else if (id == CMD_CHEAT_MONEY)
	{
		const u32 money = PlayerInfo() + G->piMoney;
		Wr<s32>(money, Rd<s32>(money) + 250000);
	}
	else if (id >= CMD_RADIO)
	{
		// as the radio button: the presses, then the game steps the car's station and retunes once its countdown is out
		const int channel = id - CMD_RADIO;
		const u32 vehicle = PedVehicle(ped);
		if (vehicle && channel >= 0 && channel <= 12)
		{
			const int n = G->numStations + 1;
			const int target = channel < G->numStations ? channel : G->numStations;
			int current = Rd<u8>(vehicle + G->vehRadio);
			current = current < G->numStations ? current : G->numStations;
			const int presses = (target - current + n) % n;
			if (presses != 0)
			{
				Wr<s32>(G->retunePresses, presses);
				Wr<s32>(G->retuneCounter, RETUNE_DELAY);
			}
			Log("radio: station %d -> %d (%d presses)", current, target, presses);
		}
	}
	else if (id >= 0)
	{
		for (int slot = 0; slot < G->numWeaponSlots; slot++)
		{
			const s32 held = Rd<s32>(ped + G->pedWeapons + slot * G->weaponSize);
			if ((id == 0 && slot == 0) || (id != 0 && held == id))
			{
				Wr<s8>(ped + G->pedChosenSlot, (s8)slot);
				Log("weapon: %d chosen (slot %d)", id, slot);
				return;
			}
		}
		Log("weapon: %d not carried", id);
	}
}

uint32_t ButtonBit(const std::string& name)
{
	// PPSSPP's CTRL_* bits (Core/HLE/sceCtrl.h)
	static const struct { const char* name; uint32_t bit; } bits[] = {
		{"UP", 0x0010}, {"RIGHT", 0x0020}, {"DOWN", 0x0040}, {"LEFT", 0x0080}, {"L", 0x0100}, {"R", 0x0200},
		{"T", 0x1000}, {"O", 0x2000}, {"X", 0x4000}, {"S", 0x8000}, {"START", 0x0008}, {"SELECT", 0x0001},
	};
	for (const auto& b : bits)
		if (name == b.name)
			return b.bit;
	return 0;
}

// the presses to come: a button (0 for a pause), down or up, and how many steps (50 ms) to hold that
struct PadStep
{
	uint32_t bit;
	bool down;
	int steps;
};
std::vector<PadStep> s_padSteps;
size_t s_padNext = 0;
int s_padWait = 0;

void TypeCheat(const std::string& word)
{
	const CheatCode* code = nullptr;
	for (int i = 0; G && i < G->numCheats; i++)
		if (word == G->cheats[i].word)
			code = &G->cheats[i];
	if (!code || !s_ctrlUpdateButtons)
	{
		Log("cheat %s: %s", word.c_str(), code ? "no button input in PPSSPP" : "no PSP code for it");
		return;
	}
	if (s_padNext >= s_padSteps.size())
	{
		s_padSteps.clear();
		s_padNext = 0;
	}
	int n = 0;
	std::string list = code->buttons, name;
	for (size_t i = 0; i <= list.size(); i++)
	{
		if (i < list.size() && list[i] != ' ')
		{
			name.push_back(list[i]);
			continue;
		}
		if (const uint32_t bit = ButtonBit(name))
		{
			s_padSteps.push_back({bit, true, 2});
			s_padSteps.push_back({bit, false, 2});
			n++;
		}
		name.clear();
	}
	Log("cheat %s: pressing %d buttons", word.c_str(), n);
}

// For finding addresses: PDA/psp_press holds button names ("START X DOWN X", "X:40" holds 40 steps, "WAIT:20" a pause),
// pressed in turn through the game's pad, in any game; the file is removed
void Press()
{
	const std::string path = std::string(DIR) + "/psp_press";
	FILE* f = fopen(path.c_str(), "r");
	if (!f)
		return;
	char buf[1024] = {};
	fread(buf, 1, sizeof(buf) - 1, f);
	fclose(f);
	Remove("psp_press");
	if (!s_ctrlUpdateButtons)
		return;
	if (s_padNext >= s_padSteps.size())
	{
		s_padSteps.clear();
		s_padNext = 0;
	}
	std::string word;
	int n = 0;
	for (const char* c = buf;; c++)
	{
		if (*c && !isspace(uint8_t(*c)))
		{
			word.push_back(*c);
			continue;
		}
		if (!word.empty())
		{
			int hold = 2;
			const size_t colon = word.find(':');
			if (colon != std::string::npos)
			{
				hold = std::max(1, atoi(word.c_str() + colon + 1));
				word.resize(colon);
			}
			if (word == "WAIT")
				s_padSteps.push_back({0, false, hold});
			else if (const uint32_t bit = ButtonBit(word))
			{
				s_padSteps.push_back({bit, true, hold});
				s_padSteps.push_back({bit, false, 2});
				n++;
			}
			word.clear();
		}
		if (!*c)
			break;
	}
	Log("press: %d buttons", n);
}

// one press or release every step; the game reads the buttons each frame
void StepPad()
{
	if (s_padWait > 0)
	{
		s_padWait--;
		return;
	}
	if (s_padNext >= s_padSteps.size())
		return;
	const PadStep& st = s_padSteps[s_padNext++];
	if (st.bit)
		s_ctrlUpdateButtons(st.down ? st.bit : 0, st.down ? 0 : st.bit);
	s_padWait = st.steps - 1;
}

void ReadInbox(u32 ped)
{
	const std::string path = std::string(DIR) + "/pda_in.bin";
	struct stat st;
	if (stat(path.c_str(), &st) != 0)
		return;
	const long nsec = st.st_mtim.tv_nsec;
	if (st.st_mtime == s_inMtime && nsec == s_inNsec && st.st_size == s_inSize && time(nullptr) - st.st_mtime >= 2)
		return;
	s32 v[INBOX_INTS];
	bool ok = false;
	if (FILE* f = fopen(path.c_str(), "rb"))
	{
		ok = fread(v, sizeof(s32), INBOX_INTS, f) == (size_t)INBOX_INTS && (u32)v[0] == INBOX_MAGIC;
		fclose(f);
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
		if (v[4])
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
			RunCommand(ped, v[2]);
		}
	}
	if (v[3] != s_lastWpSeq)
	{
		s_lastWpSeq = v[3];
		SetWaypoint(v[4] != 0, BitsFloat(v[5]), BitsFloat(v[6]));
	}
	if (v[7] != s_lastCheatSeq)
	{
		s_lastCheatSeq = v[7];
		const int len = v[8];
		if (len > 0 && len <= 32)
		{
			char text[33];
			memcpy(text, &v[9], 32);
			text[len] = 0;
			std::string word;
			for (int i = 0; i < len; i++)
				if (isalnum((unsigned char)text[i]))
					word.push_back((char)toupper((unsigned char)text[i]));
			// the weather the PDA sends as a word: set directly (the game has no code for it)
			if (word.size() == 10 && word.rfind("LCWEATHER", 0) == 0 && isdigit((unsigned char)word[9]))
				RunCommand(ped, CMD_WEATHER + (word[9] - '0'));
			else
				TypeCheat(word);
		}
	}
}

// hud.bin: the PDA shows the HUD itself, so the game's (with its radar) is switched off; 1 is its normal value
void ReadHud()
{
	int hide = 0;
	if (FILE* f = fopen((std::string(DIR) + "/hud.bin").c_str(), "rb"))
	{
		s32 v[3] = {0, 1, 100};
		const size_t n = fread(v, sizeof(s32), 3, f);
		fclose(f);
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

// A message on the pager (Vice City Stories)
bool PagerShown() { return G->pager && Rd32(G->pager + 4) != 0; }

// while hidden: off in play, on while the pause menu is up (its map draws the blips through the same flag) and
// while the pager shows a message (its text is drawn under the same flag)
void ApplyHud()
{
	if (s_hudHide == 1)
		SetHudDraw(Rd<u8>(G->menuActive) || PagerShown() ? 1 : 0);
}

// ---- Fast loading ----
// As the PS2 bridge's loading turbo (one setting for both, PDA/ps2_turbo_on, the launcher's "Fast loading" line):
// PPSSPP runs unlimited while the game loads, and at normal speed again as soon as the player is in the world.
// The Stories games have nothing to play before their world: from the boot they go through the logos and the
// loading screen straight into it (with the last save, if there is one). So loading is: the game known, nobody in
// the world yet (measured on the Thor: 31 s to the world at normal speed, 4 s in Vice City Stories).
// Only from normal speed: a fast-forward the player holds stays theirs.
constexpr int LOAD_TICKS_FIRST = 10; // ticks in a row (0.5 s) that look like loading, first
int s_turboAllowed = -1;
bool s_turbo = false;
int s_loadingTicks = 0;
std::chrono::steady_clock::time_point s_turboSince;

void StopTurbo(bool inWorld = false)
{
	if (!s_turbo)
		return;
	s_turbo = false;
	if (s_fastForward)
		*s_fastForward = false;
	if (inWorld)
		Log("fast loading: off, in the world after %.1f s",
			std::chrono::duration<double>(std::chrono::steady_clock::now() - s_turboSince).count());
}

void StepTurbo()
{
	if (!s_fastForward || !G)
		return;
	if (s_turboAllowed < 0)
		s_turboAllowed = Exists("ps2_turbo_on");
	const bool loading = s_turboAllowed && !PlayerPed();
	s_loadingTicks = loading ? s_loadingTicks + 1 : 0;
	if (loading && !s_turbo && s_loadingTicks >= LOAD_TICKS_FIRST)
	{
		if (*s_fastForward)
			return;
		*s_fastForward = true;
		s_turbo = true;
		s_turboSince = std::chrono::steady_clock::now();
		Log("fast loading: on, %s is loading", G->name);
	}
	else if (s_turbo && !loading)
		StopTurbo(true);
}

void ResetGame()
{
	StopTurbo();
	s_turboAllowed = -1;
	s_loadingTicks = 0;
	G = nullptr;
	s_blipPrevCount = -1;
	s_blipPrev.clear();
	s_waypointSlot = -1;
	s_hudHide = -1;
	s_pdaOff = -1;
	s_inboxSeeded = !Exists("pda_in.bin");
	s_inMtime = 0;
	s_inNsec = 0;
	s_inSize = -1;
	s_padSteps.clear();
	s_padNext = 0;
	s_padWait = 0;
}

// one step, 20 times a second
void StepGame(unsigned tick)
{
	if (!G)
	{
		if (tick % 20 != 0)
			return;
		G = Detect();
		if (!G)
			return;
		Remove("state.bin");
		Remove("blips.bin");
		Log("%s detected", G->name);
	}
	const u32 ped = PlayerPed();
	if (!ped)
		return;
	if (s_pdaOff < 0)
		s_pdaOff = Exists("ps2_pda_off");
	if (s_pdaOff)
	{
		if (s_hudHide == 1)
		{
			s_hudHide = 0;
			SetHudDraw(1);
			Log("%s: PDA off in the launcher, game HUD shown", G->name);
		}
		return;
	}
	ApplyHud();
	WriteState(ped);
	ReadInbox(ped);
	if (tick % 2 == 1)
	{
		WriteBlips();
		ReadHud();
	}
}

// For finding addresses: PDA/psp_watch holds an address (hex); when the u32 there changes to something else than
// 0, the memory is dumped at once (PDA/psp_watch1.bin ... psp_watch4.bin in turn) and the change logged, with the
// text it points to if it is one of the game's (16-bit characters).
u32 s_watchAddr = 0;
u32 s_watchValue = 0;
int s_watchCount = 0;

void Watch(unsigned tick)
{
	if (tick % 20 == 3)
	{
		s_watchAddr = 0;
		if (FILE* f = fopen((std::string(DIR) + "/psp_watch").c_str(), "r"))
		{
			unsigned a = 0;
			if (fscanf(f, "%x", &a) == 1 && IsRamPtr(a))
				s_watchAddr = a;
			fclose(f);
		}
	}
	if (!s_watchAddr)
		return;
	const u32 v = Rd32(s_watchAddr);
	if (v == s_watchValue)
		return;
	s_watchValue = v;
	if (!v)
		return;
	char text[121] = {};
	if (IsRamPtr(v))
		for (int i = 0; i < 120; i++)
		{
			const u16 c = Rd<u16>(v + i * 2);
			if (!c)
				break;
			text[i] = c < 128 ? (char)c : '?';
		}
	char name[32];
	snprintf(name, sizeof(name), "psp_watch%d.bin", s_watchCount % 4 + 1);
	s_watchCount++;
	Log("watch 0x%08X: 0x%08X \"%s\" -> %s", s_watchAddr, v, text, name);
	Dump(name);
}

void Run()
{
	while (!Resolve())
		std::this_thread::sleep_for(std::chrono::milliseconds(500));
	ResetGame();
	bool wasInited = false;
	for (unsigned tick = 0; s_running; tick++)
	{
		const bool inited = s_inited() && *s_base;
		if (inited != wasInited)
		{
			wasInited = inited;
			ResetGame();
		}
		if (inited)
		{
			StepPad();
			if (tick % 4 == 1 && Exists("psp_press"))
				Press();
			StepGame(tick);
			StepTurbo();
			if (tick % 4 == 0 && Exists("psp_poke"))
				Poke();
			Watch(tick);
			if (tick % 4 == 2 && Exists("psp_dump"))
			{
				Remove("psp_dump");
				Dump();
			}
		}
		std::this_thread::sleep_for(std::chrono::milliseconds(50));
	}
}
} // namespace

extern "C" JNIEXPORT jint JNI_OnLoad(JavaVM*, void*)
{
	if (!s_running.exchange(true))
		std::thread(Run).detach();
	return JNI_VERSION_1_6;
}
