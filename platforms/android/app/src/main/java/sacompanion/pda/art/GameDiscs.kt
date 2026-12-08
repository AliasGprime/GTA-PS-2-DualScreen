package sacompanion.pda.art

/**
 * What to take from each supported disc. Pure Kotlin: [extract] returns the pictures by file name
 * ("map.png", "icons/radar_north.png"…), and the app or a test decides where to write them.
 */
object GameDiscs {
    const val VICE_CITY = "vc"

    /** The disc's serial from SYSTEM.CNF's BOOT2 line ("SLUS_205.52"), or null. */
    fun serial(iso: IsoFs): String? {
        val cnf = iso.find("/SYSTEM.CNF") ?: return null
        val text = String(iso.readFile(cnf), Charsets.US_ASCII)
        return Regex("""BOOT2\s*=\s*cdrom0:\\?([^;\s]+)""", RegexOption.IGNORE_CASE).find(text)
            ?.groupValues?.get(1)?.substringAfterLast('\\')?.uppercase()
    }

    /** Which game [iso] is, as an id of this object, or null if there is nothing to extract from it. */
    fun gameOf(iso: IsoFs): String? = when (serial(iso)) {
        "SLUS_205.52" -> VICE_CITY
        else -> null
    }

    /** Text files: for Vice City, zones.txt = "name|x1|y1|x2|y2" per line (DATA/NAVIG.ZON, names from the GXT). */
    fun extractText(iso: IsoFs, game: String): Map<String, String> = when (game) {
        VICE_CITY -> mapOf("zones.txt" to zones(iso))
        else -> emptyMap()
    }

    private fun zones(iso: IsoFs): String {
        val zon = iso.find("/DATA/NAVIG.ZON")?.let { String(iso.readFile(it), Charsets.ISO_8859_1) } ?: return ""
        val names = iso.find("/TEXT/AMERICAN.GXT")?.let { gxtMain(iso.readFile(it)) } ?: emptyMap()
        val out = StringBuilder()
        for (line in zon.lines()) {
            val f = line.split(',').map { it.trim() }
            if (f.size < 8) continue
            val n = f.map { it.toFloatOrNull() }
            val x1 = n[2] ?: continue; val y1 = n[3] ?: continue
            val x2 = n[5] ?: continue; val y2 = n[6] ?: continue
            out.append(names[f[0]] ?: f[0]).append('|').append(minOf(x1, x2)).append('|').append(minOf(y1, y2))
                .append('|').append(maxOf(x1, x2)).append('|').append(maxOf(y1, y2)).append('\n')
        }
        return out.toString()
    }

    /** The MAIN table of a GTA III/VC text file: TABL, then TKEY (offset, key[8]) and TDAT (UTF-16 strings). */
    private fun gxtMain(b: ByteArray): Map<String, String> {
        if (String(b, 0, 4, Charsets.US_ASCII) != "TABL") return emptyMap()
        val p = le32(b, 16)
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
        else -> emptyMap()
    }

    /** Vice City: the radar's 8x8 grid of 128-pixel tiles (radar00..63 in GTA3.IMG) and the HUD icons. */
    private fun viceCity(iso: IsoFs): Map<String, Picture> {
        val out = LinkedHashMap<String, Picture>()
        val dir = iso.find("/MODELS/GTA3.DIR")
        val img = iso.find("/MODELS/GTA3.IMG")
        if (dir != null && img != null) {
            val archive = GtaImg(iso, dir, img)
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
            out["map.png"] = Picture("map", side, side, map)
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
