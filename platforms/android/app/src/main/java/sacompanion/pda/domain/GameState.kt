package sacompanion.pda.domain

/** Carl Johnson's stats, each as a percentage 0..100. */
data class CjStats(
    val respect: Float = 0f,
    val sexAppeal: Float = 0f,
    val muscle: Float = 0f,
    val fat: Float = 0f,
    val stamina: Float = 0f,
    val lungCapacity: Float = 0f,
    // the four skills: null = the game does not send them (old plugin), shown as "--"
    val drivingSkill: Float? = null,
    val flyingSkill: Float? = null,
    val bikeSkill: Float? = null,
    val cyclingSkill: Float? = null,
)

/**
 * Snapshot of the game as the companion sees it.
 *
 * World units: roughly -3000..+3000 on X and Y.
 * Heading: degrees, 0 = north (+Y), increasing clockwise (90 = east, +X).
 */
data class GameState(
    val playerX: Float = 0f,
    val playerY: Float = 0f,
    val playerZ: Float = 0f,
    val headingDegrees: Float = 0f,
    val health: Int = 100,
    val maxHealth: Int = 100, // 100 at the start of the game, up to 176 with the max-health stat at 1000
    val armor: Int = 0,
    val money: Int = 0,
    val wantedLevel: Int = 0, // 0..6
    val weapons: List<WeaponSlot> = emptyList(),
    val currentWeaponId: Int = 0,
    val inVehicle: Boolean = false,
    val vehicleModel: Int = 0, // model number of the vehicle CJ is in, 0 = on foot or unknown
    val sirenOn: Boolean = false, // the siren of the vehicle CJ is in is on (sent by the game script)
    val onJetpack: Boolean = false, // San Andreas: CJ flies the jetpack (sent by the bridge)
    val radioStation: Int = -1, // San Andreas station number, -1 = unknown
    val blips: List<MapBlip> = emptyList(), // the game's own map markers
    val movers: List<Mover> = emptyList(),  // markers that follow people / cars / objects
    val gameHour: Int = 12,
    val gameMinute: Int = 0,
    val gameDay: Int = 0, // 0 = Sunday ... 6 = Saturday
    val weather: Int = -1, // Vice City: 0 sunny, 1 cloudy, 2 rain, 3 fog, 4 extra sunny, 5 hurricane; -1 = not sent
    val stats: CjStats = CjStats(),
    val gangZone: String = "", // name of the zone CJ is in (8 letters), "" = unknown
    val gangDensity: List<Int> = emptyList(), // 8 gang strengths: Ballas, Grove, Vagos, SF Rifa, Da Nang, Mafia, Triads, Varrios
    val gangWar: GangWar? = null, // the game's gang war state (null until the mod has written gangwar.bin)
    val gangGrid: GangGrid? = null, // gang turf for the whole map, read from gangs.txt (null until the game has written it)
) {
    /** Only the bicycles have no radio. Motorbikes do (the police bike HPV1000 gets the police scanner), and so does the quad. */
    val vehicleHasRadio: Boolean get() = inVehicle && vehicleModel !in NoRadioModels

    /** Vehicles with the police scanner as their radio: the new scanner radio shows instead of the station logo. */
    val vehicleHasScanner: Boolean get() = inVehicle && vehicleModel in ScannerModels

    /** Vehicles with a siren that flashes the scanner icon red and blue (only when the scanner is there too). */
    val vehicleHasSiren: Boolean get() = vehicleHasScanner && vehicleModel in SirenModels

    /** The scanner icon flashes red / blue only while the siren is really on. */
    val scannerFlashing: Boolean get() = vehicleHasSiren && sirenOn

    /** San Andreas: the game's HUD has an altimeter in planes, helicopters and on the jetpack; the PDA shows it instead. */
    val showsAltimeter: Boolean get() =
        !sacompanion.pda.PdaGame.fromDisc && (onJetpack || inVehicle && vehicleModel in AircraftModels)

    val currentWeapon: WeaponSlot? get() = weapons.firstOrNull { it.id == currentWeaponId }
}

/** San Andreas' planes (Skimmer, Rustler, Beagle, Cropduster, Stuntplane, Shamal, Hydra, Nevada, AT-400, Andromada, Dodo)
 *  and helicopters (Leviathan, Hunter, Seasparrow, Sparrow, Maverick, News Maverick, Police Maverick, Cargobob, Raindance). */
private val AircraftModels = setOf(460, 476, 511, 512, 513, 519, 520, 553, 577, 592, 593, 417, 425, 447, 469, 487, 488, 497, 548, 563)

/** Scanner-icon vehicles: LSPD, SFPD, LVPD, Ranger, HPV1000, Enforcer, FBI Rancher, FBI Truck, S.W.A.T., Ambulance, Fire Truck (both models). */
private val ScannerModels = setOf(596, 597, 598, 599, 523, 427, 490, 528, 601, 416, 407, 544)

/** Of those, the ones with a siren (all of them, the HPV1000 police bike included). */
private val SirenModels = setOf(596, 597, 598, 599, 523, 427, 490, 528, 601, 416, 407, 544)

/** BMX, Bike, Mountain Bike. */
private val NoRadioModels = setOf(481, 509, 510)

/** The most health CJ can ever have: the max-health stat runs 569 (100 hp, new game) to 1000 (176 hp). */
const val ABSOLUTE_MAX_HEALTH = 176
