package sacompanion.pda.domain

/** Picks which icon is drawn for a weapon. */
enum class WeaponKind { Unarmed, Melee, Pistol, Shotgun, Smg, Rifle, Sniper, Heavy, Thrown, Molotov, Spray, Other }

data class WeaponInfo(
    val id: Int,
    val name: String,
    val kind: WeaponKind,
    val slot: Int,          // inventory slot, used to sort the weapon strip
    val clipSize: Int = 0,  // 0 = no magazine
) {
    /** False for fists, melee weapons, gifts (dildos, flowers, cane), goggles, parachute and the detonator: no counter is shown. */
    val usesAmmo: Boolean get() = kind != WeaponKind.Unarmed && kind != WeaponKind.Melee && id !in (if (sacompanion.pda.PdaGame.isGta3) III_NO_AMMO_IDS else if (sacompanion.pda.PdaGame.isVcs) VCS_NO_AMMO_IDS else if (sacompanion.pda.PdaGame.isViceCity || sacompanion.pda.PdaGame.isLcs) VC_NO_AMMO_IDS else NO_AMMO_IDS)

    /** Grenades, tear gas, molotovs, satchels. They are ordinary weapons on the wheel. */
    val isThrown: Boolean get() = kind == WeaponKind.Thrown || kind == WeaponKind.Molotov

    /** Something the game hands out because of another weapon (the detonator after a satchel charge). It goes in the lower slot, not on the wheel. */
    val isByproduct: Boolean get() = id == (if (sacompanion.pda.PdaGame.isGta3) III_DETONATOR_ID else if (sacompanion.pda.PdaGame.isVcs) VCS_DETONATOR_ID else if (sacompanion.pda.PdaGame.isViceCity || sacompanion.pda.PdaGame.isLcs) VC_DETONATOR_ID else DETONATOR_ID)
}

/**
 * San Andreas weapon ids -> name / icon kind / slot / magazine size.
 * A real data source only has to report (id, ammo); everything else is looked up here.
 */
object WeaponCatalog {
    private val all = listOf(
        WeaponInfo(0, "Fist", WeaponKind.Unarmed, 0),
        WeaponInfo(1, "Brass Knuckles", WeaponKind.Melee, 0),
        WeaponInfo(2, "Golf Club", WeaponKind.Melee, 1),
        WeaponInfo(3, "Nightstick", WeaponKind.Melee, 1),
        WeaponInfo(4, "Knife", WeaponKind.Melee, 1),
        WeaponInfo(5, "Baseball Bat", WeaponKind.Melee, 1),
        WeaponInfo(6, "Shovel", WeaponKind.Melee, 1),
        WeaponInfo(7, "Pool Cue", WeaponKind.Melee, 1),
        WeaponInfo(8, "Katana", WeaponKind.Melee, 1),
        WeaponInfo(9, "Chainsaw", WeaponKind.Melee, 1),
        WeaponInfo(10, "Purple Dildo", WeaponKind.Other, 10),
        WeaponInfo(11, "Dildo", WeaponKind.Other, 10),
        WeaponInfo(12, "Vibrator", WeaponKind.Other, 10),
        WeaponInfo(13, "Silver Vibrator", WeaponKind.Other, 10),
        WeaponInfo(14, "Flowers", WeaponKind.Other, 10),
        WeaponInfo(15, "Cane", WeaponKind.Other, 10),
        WeaponInfo(16, "Grenade", WeaponKind.Thrown, 8),
        WeaponInfo(17, "Tear Gas", WeaponKind.Thrown, 8),
        WeaponInfo(18, "Molotov", WeaponKind.Molotov, 8),
        WeaponInfo(22, "9mm Pistol", WeaponKind.Pistol, 2, 17),
        WeaponInfo(23, "Silenced 9mm", WeaponKind.Pistol, 2, 17),
        WeaponInfo(24, "Desert Eagle", WeaponKind.Pistol, 2, 7),
        WeaponInfo(25, "Shotgun", WeaponKind.Shotgun, 3, 1),
        WeaponInfo(26, "Sawn-Off", WeaponKind.Shotgun, 3, 2),
        WeaponInfo(27, "Combat Shotgun", WeaponKind.Shotgun, 3, 7),
        WeaponInfo(28, "Micro SMG", WeaponKind.Smg, 4, 50),
        WeaponInfo(29, "MP5", WeaponKind.Smg, 4, 30),
        WeaponInfo(30, "AK-47", WeaponKind.Rifle, 5, 30),
        WeaponInfo(31, "M4", WeaponKind.Rifle, 5, 50),
        WeaponInfo(32, "Tec-9", WeaponKind.Smg, 4, 50),
        WeaponInfo(33, "Country Rifle", WeaponKind.Sniper, 6, 1),
        WeaponInfo(34, "Sniper Rifle", WeaponKind.Sniper, 6, 1),
        WeaponInfo(35, "RPG", WeaponKind.Heavy, 7, 1),
        WeaponInfo(36, "HS Rocket", WeaponKind.Heavy, 7, 1),
        WeaponInfo(37, "Flamethrower", WeaponKind.Heavy, 7),
        WeaponInfo(38, "Minigun", WeaponKind.Heavy, 7),
        WeaponInfo(39, "Satchel Charge", WeaponKind.Thrown, 8),
        WeaponInfo(40, "Detonator", WeaponKind.Thrown, 12), // handed to CJ when he places satchel charges; shown with the thrown weapons
        WeaponInfo(41, "Spray Can", WeaponKind.Spray, 9),
        WeaponInfo(42, "Extinguisher", WeaponKind.Spray, 9),
        WeaponInfo(43, "Camera", WeaponKind.Other, 9),
        WeaponInfo(44, "Night Vision", WeaponKind.Other, 11),
        WeaponInfo(45, "Thermal Goggles", WeaponKind.Other, 11),
        WeaponInfo(46, "Parachute", WeaponKind.Other, 11),
    )
    private val byId = all.associateBy { it.id }

    /** Vice City's weapons, by its own numbers (CWeaponInfo / weapon.dat order). */
    private val viceCity = listOf(
        WeaponInfo(0, "Fist", WeaponKind.Unarmed, 0),
        WeaponInfo(1, "Brass Knuckles", WeaponKind.Melee, 0),
        WeaponInfo(2, "Screwdriver", WeaponKind.Melee, 1),
        WeaponInfo(3, "Golf Club", WeaponKind.Melee, 1),
        WeaponInfo(4, "Nightstick", WeaponKind.Melee, 1),
        WeaponInfo(5, "Knife", WeaponKind.Melee, 1),
        WeaponInfo(6, "Baseball Bat", WeaponKind.Melee, 1),
        WeaponInfo(7, "Hammer", WeaponKind.Melee, 1),
        WeaponInfo(8, "Meat Cleaver", WeaponKind.Melee, 1),
        WeaponInfo(9, "Machete", WeaponKind.Melee, 1),
        WeaponInfo(10, "Katana", WeaponKind.Melee, 1),
        WeaponInfo(11, "Chainsaw", WeaponKind.Melee, 1),
        WeaponInfo(12, "Grenade", WeaponKind.Thrown, 2),
        WeaponInfo(13, "Remote Grenade", WeaponKind.Thrown, 2),
        WeaponInfo(14, "Tear Gas", WeaponKind.Thrown, 2),
        WeaponInfo(15, "Molotov", WeaponKind.Molotov, 2),
        WeaponInfo(17, ".45 Pistol", WeaponKind.Pistol, 3, 17),
        WeaponInfo(18, "Python", WeaponKind.Pistol, 3, 6),
        WeaponInfo(19, "Shotgun", WeaponKind.Shotgun, 4, 1),
        WeaponInfo(20, "Spas 12", WeaponKind.Shotgun, 4, 7),
        WeaponInfo(21, "Stubby Shotgun", WeaponKind.Shotgun, 4, 1),
        WeaponInfo(22, "Tec 9", WeaponKind.Smg, 5, 50),
        WeaponInfo(23, "Uzi", WeaponKind.Smg, 5, 50),
        WeaponInfo(24, "Silenced Ingram", WeaponKind.Smg, 5, 30),
        WeaponInfo(25, "MP5", WeaponKind.Smg, 5, 30),
        WeaponInfo(26, "M4", WeaponKind.Rifle, 6, 30),
        WeaponInfo(27, "Ruger", WeaponKind.Rifle, 6, 30),
        WeaponInfo(28, "Sniper Rifle", WeaponKind.Sniper, 7, 1),
        WeaponInfo(29, "Laser Sniper", WeaponKind.Sniper, 7, 1),
        WeaponInfo(30, "Rocket Launcher", WeaponKind.Heavy, 8, 1),
        WeaponInfo(31, "Flame Thrower", WeaponKind.Heavy, 8),
        WeaponInfo(32, "M60", WeaponKind.Heavy, 8, 100),
        WeaponInfo(33, "Minigun", WeaponKind.Heavy, 8),
        WeaponInfo(34, "Detonator", WeaponKind.Other, 12),
        WeaponInfo(36, "Camera", WeaponKind.Other, 9),
    ).associateBy { it.id }

    /** GTA III's weapons, by its own numbers (also the slot that holds each one). */
    private val gta3 = listOf(
        WeaponInfo(0, "Fist", WeaponKind.Unarmed, 0),
        WeaponInfo(1, "Baseball Bat", WeaponKind.Melee, 1),
        WeaponInfo(2, "Pistol", WeaponKind.Pistol, 3, 12),
        WeaponInfo(3, "Uzi", WeaponKind.Smg, 5, 25),
        WeaponInfo(4, "Shotgun", WeaponKind.Shotgun, 4, 1),
        WeaponInfo(5, "AK-47", WeaponKind.Rifle, 6, 30),
        WeaponInfo(6, "M16", WeaponKind.Rifle, 6, 60),
        WeaponInfo(7, "Sniper Rifle", WeaponKind.Sniper, 7, 1),
        WeaponInfo(8, "Rocket Launcher", WeaponKind.Heavy, 8, 1),
        WeaponInfo(9, "Flamethrower", WeaponKind.Heavy, 8),
        WeaponInfo(10, "Molotov", WeaponKind.Molotov, 2),
        WeaponInfo(11, "Grenade", WeaponKind.Thrown, 2),
        WeaponInfo(12, "Detonator", WeaponKind.Other, 12),
    ).associateBy { it.id }

    /** Liberty City Stories: Vice City's numbers; a few weapons are others there (as their HUD icons show). */
    private val lcs = viceCity + listOf(
        WeaponInfo(2, "Chisel", WeaponKind.Melee, 1),
        WeaponInfo(3, "Hockey Stick", WeaponKind.Melee, 1),
        WeaponInfo(7, "Axe", WeaponKind.Melee, 1),
        WeaponInfo(17, "Pistol", WeaponKind.Pistol, 3, 17),
        WeaponInfo(27, "AK-47", WeaponKind.Rifle, 6, 30),
    ).associateBy { it.id }

    /**
     * Vice City Stories' weapons, by its own numbers 0-39: the order of the weapon names in the ELF (0x4C3548) and of
     * the game's weapon table, each checked by its model (28 is the M16, 29 the AK-47; 18 is the rocket, 37 the
     * helicopter's cannon). Names from the GXT's WEAPnn.
     */
    private val vcs = listOf(
        WeaponInfo(0, "Fist", WeaponKind.Unarmed, 0),
        WeaponInfo(1, "Brass Knuckles", WeaponKind.Melee, 0),
        WeaponInfo(2, "Butterfly Knife", WeaponKind.Melee, 1),
        WeaponInfo(3, "Golf Club", WeaponKind.Melee, 1),
        WeaponInfo(4, "Nightstick", WeaponKind.Melee, 1),
        WeaponInfo(5, "Knife", WeaponKind.Melee, 1),
        WeaponInfo(6, "Baseball Bat", WeaponKind.Melee, 1),
        WeaponInfo(7, "Hand Axe", WeaponKind.Melee, 1),
        WeaponInfo(8, "Gaff Hook", WeaponKind.Melee, 1),
        WeaponInfo(9, "Machete", WeaponKind.Melee, 1),
        WeaponInfo(10, "Katana", WeaponKind.Melee, 1),
        WeaponInfo(11, "Chainsaw", WeaponKind.Melee, 1),
        WeaponInfo(12, "Grenades", WeaponKind.Thrown, 2),
        WeaponInfo(13, "Remote Grenades", WeaponKind.Thrown, 2),
        WeaponInfo(14, "Land Mine", WeaponKind.Thrown, 2),
        WeaponInfo(15, "Sea Mine", WeaponKind.Thrown, 2),
        WeaponInfo(16, "Tear Gas", WeaponKind.Thrown, 2),
        WeaponInfo(17, "Molotovs", WeaponKind.Molotov, 2),
        WeaponInfo(19, "Pistol", WeaponKind.Pistol, 3, 17),
        WeaponInfo(20, "Python", WeaponKind.Pistol, 3, 6),
        WeaponInfo(21, "Shotgun", WeaponKind.Shotgun, 4, 1),
        WeaponInfo(22, "Spaz 12", WeaponKind.Shotgun, 4, 7),
        WeaponInfo(23, "Stubby Shotgun", WeaponKind.Shotgun, 4, 1),
        WeaponInfo(24, "Scorpion", WeaponKind.Smg, 5, 50),
        WeaponInfo(25, "Micro SMG", WeaponKind.Smg, 5, 50),
        WeaponInfo(26, "Mac", WeaponKind.Smg, 5, 30),
        WeaponInfo(27, "SMG", WeaponKind.Smg, 5, 30),
        WeaponInfo(28, "Assault Rifle", WeaponKind.Rifle, 6, 30),
        WeaponInfo(29, "AK", WeaponKind.Rifle, 6, 30),
        WeaponInfo(30, "Sniper", WeaponKind.Sniper, 7, 1),
        WeaponInfo(31, "Laser Sniper", WeaponKind.Sniper, 7, 1),
        WeaponInfo(32, "Rocket Launcher", WeaponKind.Heavy, 8, 1),
        WeaponInfo(33, "Flame-Thrower", WeaponKind.Heavy, 8),
        WeaponInfo(34, "M249", WeaponKind.Heavy, 8, 100),
        WeaponInfo(35, "Minigun", WeaponKind.Heavy, 8),
        WeaponInfo(36, "Detonator", WeaponKind.Other, 12),
        WeaponInfo(38, "Camera", WeaponKind.Other, 9),
        WeaponInfo(39, "Binoculars", WeaponKind.Other, 9),
    ).associateBy { it.id }

    fun info(id: Int): WeaponInfo =
        (if (sacompanion.pda.PdaGame.isGta3) gta3[id] else if (sacompanion.pda.PdaGame.isVcs) vcs[id] else if (sacompanion.pda.PdaGame.isLcs) lcs[id] else if (sacompanion.pda.PdaGame.isViceCity) viceCity[id] else byId[id]) ?: WeaponInfo(id, "Unknown", WeaponKind.Other, 99)
}

const val DETONATOR_ID = 40

/** Vice City: the detonator of the remote grenades, and the weapons with no counter. */
const val VC_DETONATOR_ID = 34
const val III_DETONATOR_ID = 12
private val III_NO_AMMO_IDS = setOf(III_DETONATOR_ID)
private val VC_NO_AMMO_IDS = setOf(VC_DETONATOR_ID)
const val VCS_DETONATOR_ID = 36
private val VCS_NO_AMMO_IDS = setOf(VCS_DETONATOR_ID, 39)

/** Gifts (10-15), detonator, night vision, thermal goggles, parachute. Fists (0) and melee (1-9) are covered by their kind. */
private val NO_AMMO_IDS = setOf(10, 11, 12, 13, 14, 15, DETONATOR_ID, 44, 45, 46)

/**
 * Inventory slots 1..12 (slot 0 is fists / brass knuckles). When the player has a weapon in every one of them the game
 * has no room left for the fists, so they cannot be selected any more.
 */
private const val LAST_SLOT = 12

/**
 * The weapons to show on the wheel, sorted like the game's inventory. Fists are only added when the game really lets
 * the player switch to them: not when every slot is filled, and not when brass knuckles already sit in slot 0.
 * If the game says the fists are in hand they are always shown.
 */
fun wheelWeapons(all: List<WeaponSlot>, currentWeaponId: Int): List<WeaponSlot> {
    val owned = all.filter { !it.info.isByproduct }.sortedBy { it.info.slot * 100 + it.id }
    if (owned.any { it.id == 0 }) return owned
    val slotsUsed = all.map { it.info.slot }.filter { it in 1..LAST_SLOT }.toSet()
    val allFull = (1..LAST_SLOT).all { it in slotsUsed }
    val knucklesInSlot0 = owned.any { it.info.slot == 0 }
    val fistAvailable = currentWeaponId == 0 || !(allFull || knucklesInSlot0)
    return if (fistAvailable) listOf(WeaponSlot(0)) + owned else owned
}

/** One weapon the player is carrying. [ammoTotal] includes the rounds in the magazine. */
data class WeaponSlot(
    val id: Int,
    val ammoTotal: Int = 0,
    val ammoInClip: Int = 0,
) {
    val info: WeaponInfo get() = WeaponCatalog.info(id)

    /** HUD text as "reserve-clip" (e.g. 652-50). Empty for fists and melee weapons. */
    val hudAmmo: String
        get() {
            if (!info.usesAmmo || info.isByproduct) return "" // the detonator has no count in the game's HUD
            if (info.clipSize <= 1) return ammoTotal.toString()
            val clip = ammoInClip.coerceIn(0, ammoTotal)
            return "${ammoTotal - clip}-$clip"
        }
}
