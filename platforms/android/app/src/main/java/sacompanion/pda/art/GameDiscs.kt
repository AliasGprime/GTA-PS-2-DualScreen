package sacompanion.pda.art

/**
 * What to take from each supported disc. Pure Kotlin: [extract] returns the pictures by file name
 * ("map.png", "icons/radar_north.png"…), and the app or a test decides where to write them.
 */
object GameDiscs {
    const val VICE_CITY = "vc"
    const val GTA3 = "iii"
    const val LCS = "lcs"
    const val VCS = "vcs"

    /** The disc's serial from SYSTEM.CNF's BOOT2 line ("SLUS_205.52"), or null. */
    fun serial(iso: IsoFs): String? {
        val cnf = iso.find("/SYSTEM.CNF") ?: return null
        val text = String(iso.readFile(cnf), Charsets.US_ASCII)
        return Regex("""BOOT2\s*=\s*cdrom0:\\?([^;\s]+)""", RegexOption.IGNORE_CASE).find(text)
            ?.groupValues?.get(1)?.substringAfterLast('\\')?.uppercase()
    }

    /** Which game [iso] is, as an id of this object, or null if there is nothing to extract from it. */
    fun gameOf(iso: IsoFs): String? = when (serial(iso)) {
        "SLUS_205.52", "SLES_510.61" -> VICE_CITY  // the European discs have the same files (AMERICAN.GXT included)
        "SLUS_200.62", "SLES_503.30" -> GTA3
        "SLUS_214.23", "SLES_541.35" -> LCS
        "SLUS_215.90", "SLES_546.22" -> VCS
        else -> null
    }

    /** Text files: zones.txt = "name|x1|y1|x2|y2" per line (Vice City's DATA/NAVIG.ZON, GTA III's DATA/GTA3.ZON, names from the GXT). */
    fun extractText(iso: IsoFs, game: String): Map<String, String> = when (game) {
        VICE_CITY -> mapOf("zones.txt" to zones(iso, "/DATA/NAVIG.ZON"))
        GTA3 -> mapOf("zones.txt" to zones(iso, "/DATA/GTA3.ZON", namedOnly = true))
        LCS -> mapOf("zones.txt" to lcsZones(iso))
        VCS -> mapOf("zones.txt" to lcsZones(iso, "/PS2/GAME.DTZ", "/ENGLISH.GXT", "DTOWN"))
        else -> emptyMap()
    }

    /**
     * Liberty City Stories has no .ZON file: its zones are in GAME.DTZ, 0x38-byte records (name[8], x1 y1 z1 x2 y2 z2,
     * type, level). The map's ones (type 0, 1 for the bridges) come first, from the whole city (level 0, left out:
     * at sea the game names nothing) through the districts and islands; the info zones (type 2) follow.
     * Vice City Stories keeps them the same way ([dtz], [gxt] and a district it has, [anchor]).
     */
    private fun lcsZones(iso: IsoFs, dtz: String = "/CHK/PS2/GAME.DTZ", gxt: String = "/TEXT/ENGLISH.GXT", anchor: String = "PORT_W"): String {
        val game = iso.find(dtz)?.let { runCatching { inflate(iso.readFile(it)) }.getOrNull() } ?: return ""
        val names = iso.find(gxt)?.let { gxtMain(iso.readFile(it)) } ?: emptyMap()
        fun name(at: Int): String? {
            if (at < 0 || at + 0x38 > game.size) return null
            val n = String(game, at, 8, Charsets.ISO_8859_1).substringBefore('\u0000')
            return n.takeIf { it.isNotEmpty() && it.all { c -> c.isUpperCase() || c.isDigit() || c == '_' } }
        }
        fun f(at: Int) = java.lang.Float.intBitsToFloat(le32(game, at))
        // a district every version has, as a map zone
        val key = anchor.padEnd(8, '\u0000').toByteArray(Charsets.ISO_8859_1)
        var at = -1
        var i = 0
        while (i <= game.size - 0x38) {
            if (game[i] == key[0] && (0 until 8).all { game[i + it] == key[it] } && le32(game, i + 32) == 0) { at = i; break }
            i += 4
        }
        if (at < 0) return ""
        while (name(at - 0x38) != null && le32(game, at - 0x38 + 32) in 0..1) at -= 0x38
        val out = StringBuilder()
        while (true) {
            val n = name(at) ?: break
            if (le32(game, at + 32) !in 0..1) break
            val label = names[n]
            if (label != null && le32(game, at + 36) != 0) {
                val x1 = f(at + 8); val y1 = f(at + 12); val x2 = f(at + 20); val y2 = f(at + 24)
                out.append(label).append('|').append(minOf(x1, x2)).append('|').append(minOf(y1, y2))
                    .append('|').append(maxOf(x1, x2)).append('|').append(maxOf(y1, y2)).append('\n')
            }
            at += 0x38
        }
        return out.toString()
    }

    /** [namedOnly]: leave out the zones the text file has no name for (GTA III's islands and road pieces). */
    private fun zones(iso: IsoFs, file: String, namedOnly: Boolean = false): String {
        val zon = iso.find(file)?.let { String(iso.readFile(it), Charsets.ISO_8859_1) } ?: return ""
        // GTA III's European discs name their English text ENGLISH.GXT
        val names = (iso.find("/TEXT/AMERICAN.GXT") ?: iso.find("/TEXT/ENGLISH.GXT"))?.let { gxtMain(iso.readFile(it)) } ?: emptyMap()
        val out = StringBuilder()
        for (line in zon.lines()) {
            val f = line.split(',').map { it.trim() }
            if (f.size < 8) continue
            val n = f.map { it.toFloatOrNull() }
            val x1 = n[2] ?: continue; val y1 = n[3] ?: continue
            val x2 = n[5] ?: continue; val y2 = n[6] ?: continue
            if (namedOnly && names[f[0]] == null) continue
            out.append(names[f[0]] ?: f[0]).append('|').append(minOf(x1, x2)).append('|').append(minOf(y1, y2))
                .append('|').append(maxOf(x1, x2)).append('|').append(maxOf(y1, y2)).append('\n')
        }
        return out.toString()
    }

    /**
     * The MAIN table of a GTA III/VC text file: TKEY (offset, key[8]) and TDAT (UTF-16 strings); Vice City puts a
     * TABL of tables before them, GTA III starts with the TKEY.
     */
    private fun gxtMain(b: ByteArray): Map<String, String> {
        val head = String(b, 0, 4, Charsets.US_ASCII)
        if (head != "TABL" && head != "TKEY") return emptyMap()
        val p = if (head == "TKEY") 0 else le32(b, 16)
        if (p + 8 > b.size || String(b, p, 4, Charsets.US_ASCII) != "TKEY") return emptyMap()
        val keysSize = le32(b, p + 4)
        val d = p + 8 + keysSize
        if (d + 8 > b.size || String(b, d, 4, Charsets.US_ASCII) != "TDAT") return emptyMap()
        val data = d + 8
        val out = HashMap<String, String>()
        for (k in 0 until keysSize / 12) {
            val e = p + 8 + 12 * k
            val key = String(b, e + 4, 8, Charsets.US_ASCII).substringBefore('\u0000')
            var o = data + le32(b, e)
            val sb = StringBuilder()
            while (o + 1 < b.size) {
                val c = (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8)
                if (c == 0) break
                sb.append(c.toChar()); o += 2
            }
            out[key] = sb.toString()
        }
        return out
    }

    fun extract(iso: IsoFs, game: String): Map<String, Picture> = when (game) {
        VICE_CITY -> viceCity(iso)
        GTA3 -> gta3(iso)
        LCS -> lcs(iso)
        VCS -> lcs(iso, "/GTA3PS2.IMG", "/PS2/GAME.DTZ", VCS_WEAPON_MODELS, emptyList())
        else -> emptyMap()
    }

    /**
     * Liberty City Stories: no RenderWare files but Leeds' own blocks ([LeedsTex]). The radar tiles (radar00..63)
     * and the weapons' HUD icons are texture blocks ("xet") at 2048-byte boundaries of MODELS/GTA3PS2.IMG, each
     * icon named as its weapon's model; the radar sprites and the fist are in CHK/PS2/GAME.DTZ (zlib).
     */
    private fun lcs(
        iso: IsoFs, imgPath: String = "/MODELS/GTA3PS2.IMG", dtzPath: String = "/CHK/PS2/GAME.DTZ",
        weaponModels: Map<Int, String> = LCS_WEAPON_MODELS, stationLogos: List<String> = LCS_STATION_LOGOS,
    ): Map<String, Picture> {
        val out = LinkedHashMap<String, Picture>()
        iso.find(imgPath)?.let { img ->
            val tiles = HashMap<Int, Picture>()
            val wanted = weaponModels.values.toHashSet()
            val icons = HashMap<String, Picture>()
            val window = 4 shl 20
            var at = 0L
            while (at < img.size) {
                val n = minOf(window.toLong(), img.size - at).toInt()
                val buf = iso.read(img, at, n)
                var o = 0
                while (o + 16 <= n) {
                    if (buf[o] == 'x'.code.toByte() && buf[o + 1] == 'e'.code.toByte() && buf[o + 2] == 't'.code.toByte() && buf[o + 3].toInt() == 0) {
                        val size = le32(buf, o + 8)
                        if (size in 64..(1 shl 20) && at + o + size <= img.size) {
                            val block = iso.read(img, at + o, size)
                            for (t in LeedsTex.textures(block)) {
                                val name = t.name.lowercase()
                                val tile = if (name.length == 7 && name.startsWith("radar")) name.substring(5).toIntOrNull() else null
                                if (tile != null && tile in 0..63 && t.width == 128 && t.height == 128 && tile !in tiles)
                                    tiles[tile] = LeedsTex.decode(block, t)
                                else if (name in wanted && name !in icons && t.width == 64 && t.height == 64)
                                    LeedsTex.decode(block, t).takeIf { looksLikeIcon(it) }?.let { icons[name] = it }
                            }
                        }
                    }
                    o += 2048
                }
                at += n
            }
            if (tiles.isNotEmpty()) out["map.png"] = tileMap(tiles)
            for ((id, model) in weaponModels) icons[model]?.let { out["weapons/$id.png"] = it }
        }
        iso.find(dtzPath)?.let { dtz ->
            val game = runCatching { inflate(iso.readFile(dtz)) }.getOrNull() ?: return@let
            for (t in LeedsTex.textures(game)) {
                val name = t.name.lowercase()
                if (t.width > 128 || t.height > 128 || out.containsKey("icons/$name.png")) continue
                val pic = LeedsTex.decode(game, t)
                out["icons/$name.png"] = pic
                if (name == "fist") out["weapons/0.png"] = pic
            }
            // radio/<station>.png: the Audio menu's logos, in the menu's texture block, itself a zlib stream inside GAME.DTZ
            var i = 0
            while (stationLogos.isNotEmpty() && i < game.size - 2) {
                if (game[i] == 0x78.toByte() && game[i + 1] == 0xDA.toByte() && startsBlock(game, i)) {
                    val block = runCatching { inflate(game, i) }.getOrNull()
                    if (block != null) {
                        val byName = LeedsTex.textures(block).associateBy { it.name.lowercase() }
                        stationLogos.forEachIndexed { station, n ->
                            byName[n]?.let { out["radio/$station.png"] = LeedsTex.decode(block, it) }
                        }
                    }
                }
                i += 4
            }
        }
        return out
    }

    /** Whether the zlib stream at [at] inflates to a texture block ("xet"). */
    private fun startsBlock(b: ByteArray, at: Int): Boolean = runCatching {
        val inf = java.util.zip.Inflater()
        inf.setInput(b, at, minOf(4096, b.size - at))
        val head = ByteArray(4)
        val n = inf.inflate(head)
        inf.end()
        n == 4 && head[0] == 'x'.code.toByte() && head[1] == 'e'.code.toByte() && head[2] == 't'.code.toByte() && head[3] == 0.toByte()
    }.getOrDefault(false)

    /** A HUD weapon icon, not the model's skin of the same name: clear corners, a dark frame at the top. */
    private fun looksLikeIcon(p: Picture): Boolean {
        fun at(x: Int, y: Int) = p.argb[y * p.width + x]
        fun dark(c: Int) = (c ushr 24) > 200 && ((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF) < 60
        return (at(1, 1) ushr 24) < 40 && dark(at(3, 3)) && dark(at(32, 3)) && (at(62, 62) ushr 24) < 40
    }

    private fun inflate(b: ByteArray, from: Int = 0): ByteArray {
        val inf = java.util.zip.Inflater()
        inf.setInput(b, from, b.size - from)
        val out = java.io.ByteArrayOutputStream(b.size * 3)
        val buf = ByteArray(1 shl 16)
        while (!inf.finished()) {
            val n = inf.inflate(buf)
            if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
            out.write(buf, 0, n)
        }
        inf.end()
        return out.toByteArray()
    }

    /** The radar map from its 8x8 tiles of 128 pixels (missing ones are sea). */
    private fun tileMap(tiles: Map<Int, Picture>): Picture {
        val tile = 128
        val grid = 8
        val side = tile * grid
        val map = IntArray(side * side) { 0xFF8DC4F0.toInt() }
        for ((i, pic) in tiles) {
            val ox = (i % grid) * tile
            val oy = (i / grid) * tile
            for (y in 0 until tile) System.arraycopy(pic.argb, y * tile, map, (oy + y) * side + ox, tile)
        }
        for (i in map.indices) map[i] = overSea(map[i])
        return Picture("map", side, side, map)
    }

    /** Liberty City Stories' weapon numbers (Vice City's) and the model whose texture block holds the HUD icon. */
    private val LCS_WEAPON_MODELS = mapOf(
        1 to "brassknuckle", 2 to "chisel", 3 to "hockeystick", 4 to "nitestick", 5 to "knifecur", 6 to "bat",
        7 to "handaxe", 8 to "cleaver", 9 to "machete", 10 to "katana", 11 to "chnsaw", 12 to "grenade", 13 to "grenade",
        14 to "teargas", 15 to "molotov", 16 to "rocketla", 17 to "glock17", 18 to "python", 19 to "chromegun",
        20 to "shotgspa", 21 to "buddyshot", 22 to "tec9", 23 to "uzi", 24 to "ingramsl", 25 to "mp5k", 26 to "m4",
        27 to "ak47", 28 to "sniper", 29 to "laser", 30 to "rocketla", 31 to "flame", 32 to "m60", 33 to "minigun",
        34 to "bomb", 35 to "minigun", 36 to "camera",
    )

    /** The radar's 8x8 grid of 128-pixel tiles (radar00..63 in GTA3.IMG), as one picture. */
    private fun radarMap(archive: GtaImg): Picture {
        val tile = 128
        val grid = 8
        val side = tile * grid
        val map = IntArray(side * side) { 0xFF8DC4F0.toInt() }  // sea colour where a tile is missing
        for (i in 0 until grid * grid) {
            val pic = archive.read("radar%02d.txd".format(i))?.let { Ps2Txd.decode(it).firstOrNull() } ?: continue
            if (pic.width != tile || pic.height != tile) continue
            val ox = (i % grid) * tile
            val oy = (i / grid) * tile
            for (y in 0 until tile) System.arraycopy(pic.argb, y * tile, map, (oy + y) * side + ox, tile)
        }
        // GTA III's tiles leave the water transparent: lay them on the sea colour
        for (i in map.indices) map[i] = overSea(map[i])
        return Picture("map", side, side, map)
    }

    /**
     * GTA III: the radar map, the HUD icons (radar sprites and weapons, all in HUD.TXD) and the radio logos
     * (fe_radio1..9 in FRONTEND.TXD, not in the stations' order: see [III_STATION_LOGOS]).
     */
    private fun gta3(iso: IsoFs): Map<String, Picture> {
        val out = LinkedHashMap<String, Picture>()
        val dir = iso.find("/MODELS/GTA3.DIR")
        val img = iso.find("/MODELS/GTA3.IMG")
        if (dir != null && img != null) out["map.png"] = radarMap(GtaImg(iso, dir, img))
        iso.find("/MODELS/HUD.TXD")?.let { hud ->
            val byName = Ps2Txd.decode(iso.readFile(hud)).associateBy { it.name.lowercase() }
            for ((name, pic) in byName) out["icons/$name.png"] = pic
            III_WEAPON_ICONS.forEachIndexed { id, name -> byName[name]?.let { out["weapons/$id.png"] = it } }
        }
        iso.find("/MODELS/FRONTEND.TXD")?.let { fe ->
            val byName = Ps2Txd.decode(iso.readFile(fe)).associateBy { it.name.lowercase() }
            III_STATION_LOGOS.forEachIndexed { station, n -> byName["fe_radio$n"]?.let { out["radio/$station.png"] = it } }
        }
        return out
    }

    private fun overSea(argb: Int): Int {
        val a = argb ushr 24
        if (a == 0xFF) return argb
        val sea = 0xFF8DC4F0.toInt()
        fun mix(shift: Int) = (((argb shr shift) and 0xFF) * a + ((sea shr shift) and 0xFF) * (255 - a)) / 255
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /**
     * GTA III's stations in the game's order (0 Head Radio, 1 Double Clef, 2 K-JAH, 3 Rise FM, 4 Lips 106, 5 Game FM,
     * 6 MSX FM, 7 Flashback, 8 Chatterbox), by the number of their fe_radio logo.
     */
    private val III_STATION_LOGOS = listOf(1, 2, 5, 7, 8, 3, 4, 6, 9)

    /** GTA III's weapon numbers (0 fist .. 12 detonator) and their HUD.TXD icon. */
    private val III_WEAPON_ICONS = listOf(
        "fist", "bat", "pistol", "uzi", "shotgun", "ak47", "m16", "sniper", "rocket", "flame", "molotov", "grenade", "detonator",
    )

    /** Vice City: the radar's 8x8 grid of 128-pixel tiles (radar00..63 in GTA3.IMG) and the HUD icons. */
    private fun viceCity(iso: IsoFs): Map<String, Picture> {
        val out = LinkedHashMap<String, Picture>()
        val dir = iso.find("/MODELS/GTA3.DIR")
        val img = iso.find("/MODELS/GTA3.IMG")
        if (dir != null && img != null) {
            val archive = GtaImg(iso, dir, img)
            out["map.png"] = radarMap(archive)
            // weapons/<weapon number>.png: the HUD icon, the texture named as its model's .txd
            for ((id, model) in VC_WEAPON_MODELS) {
                val pics = archive.read("$model.txd")?.let { Ps2Txd.decode(it) } ?: continue
                val icon = pics.firstOrNull { it.name.equals(model, ignoreCase = true) } ?: continue
                out["weapons/$id.png"] = icon
            }
        }
        iso.find("/MODELS/HUD.TXD")?.let { hud ->
            for (pic in Ps2Txd.decode(iso.readFile(hud))) {
                out["icons/${pic.name.lowercase()}.png"] = pic
                if (pic.name.equals("fist", ignoreCase = true)) out["weapons/0.png"] = pic
            }
        }
        // radio/<station>.png: the logos of the Audio menu
        iso.find("/MODELS/FRONTEN2.TXD")?.let { fe ->
            val byName = Ps2Txd.decode(iso.readFile(fe)).associateBy { it.name.lowercase() }
            VC_STATION_LOGOS.forEachIndexed { station, name -> byName[name]?.let { out["radio/$station.png"] = it } }
        }
        return out
    }

    /** Vice City's radio stations in the game's order (0 Wildstyle .. 8 Wave 103), by their logo's name. */
    /** Liberty City Stories' logos, by station (0-9). */
    /** Vice City Stories' weapons (its own numbers, see Weapons.kt) and their HUD icon, named as the model. */
    private val VCS_WEAPON_MODELS = mapOf(
        1 to "brassknuckle", 2 to "butt_knife", 3 to "golfclub", 4 to "nitestick", 5 to "knifecur", 6 to "bat",
        7 to "handaxe", 8 to "gaff", 9 to "machete", 10 to "katana", 11 to "chnsaw", 12 to "grenade", 13 to "bomb",
        14 to "landmine", 16 to "teargas", 17 to "molotov", 19 to "beretta", 20 to "python", 21 to "chromegun",
        22 to "shotgspa", 23 to "buddyshot", 24 to "skorpion", 25 to "uzi", 26 to "ingramsl", 27 to "mplng",
        28 to "m16", 29 to "ak47", 30 to "sniper", 31 to "laser", 32 to "rocketla", 33 to "flame", 34 to "m249",
        35 to "minigun", 36 to "bomb", 38 to "camera", 39 to "binoculars",
    )

    private val LCS_STATION_LOGOS = listOf(
        "head", "doubleclef", "kjah", "rise", "lips106", "radiodelmundo", "msx", "flashback", "libertyjam", "libertyfree",
    )
    private val VC_STATION_LOGOS = listOf("wildstyle", "flash", "kchat", "fever", "vrock", "vcpr", "espantoso", "emotion", "wave103")

    /** Vice City's weapon numbers and their models (whose .txd holds the HUD icon). */
    private val VC_WEAPON_MODELS = mapOf(
        1 to "brassknuckle", 2 to "screwdriver", 3 to "golfclub", 4 to "nitestick", 5 to "knifecur", 6 to "bat",
        7 to "hammer", 8 to "cleaver", 9 to "machete", 10 to "katana", 11 to "chnsaw", 12 to "grenade", 13 to "bomb",
        14 to "teargas", 15 to "molotov", 16 to "missile", 17 to "colt45", 18 to "python", 19 to "chromegun",
        20 to "shotgspa", 21 to "buddyshot", 22 to "tec9", 23 to "uzi", 24 to "ingramsl", 25 to "mp5lng", 26 to "m4",
        27 to "ruger", 28 to "sniper", 29 to "laser", 30 to "rocketla", 31 to "flame", 32 to "m60", 33 to "minigun",
        34 to "bomb", 36 to "camera",
    )
}
