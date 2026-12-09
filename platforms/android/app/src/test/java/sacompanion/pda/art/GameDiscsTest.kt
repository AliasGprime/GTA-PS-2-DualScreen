package sacompanion.pda.art

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.io.RandomAccessFile
import javax.imageio.ImageIO

/** Runs only with GAMEART_ISO set to a Vice City, GTA III or Liberty City Stories disc image; writes the pictures to GAMEART_OUT if set. */
class GameDiscsTest {
    @Test
    fun viceCityMapAndIcons() {
        val path = System.getenv("GAMEART_ISO")
        assumeTrue(path != null && File(path).isFile)
        RandomAccessFile(path, "r").use { raf ->
            val iso = IsoFs { offset, size ->
                ByteArray(size).also { raf.seek(offset); raf.readFully(it) }
            }
            val game = GameDiscs.gameOf(iso)
            val pics = GameDiscs.extract(iso, game!!)
            val map = pics.getValue("map.png")
            assertEquals(1024, map.width)
            if (game == GameDiscs.VCS) {
                System.err.println(pics.keys.sorted())
                assertEquals(37, pics.keys.count { it.startsWith("weapons/") })
                org.junit.Assert.assertTrue(pics.containsKey("weapons/0.png"))
                for (n in listOf(28, 29, 36, 39)) org.junit.Assert.assertTrue("weapons/$n.png", pics.containsKey("weapons/$n.png"))
                org.junit.Assert.assertTrue(pics.containsKey("icons/radar_lance.png"))
                org.junit.Assert.assertTrue(pics.containsKey("icons/radar_save.png"))
                val zones = GameDiscs.extractText(iso, game).getValue("zones.txt")
                System.err.println(zones)
                for (n in listOf("Downtown|", "Fort Baxter|", "Ocean Beach|", "Little Haiti|", "Prawn Island|"))
                    org.junit.Assert.assertTrue(n, zones.contains(n))
                org.junit.Assert.assertFalse(zones, zones.contains("Vice City|"))
                save(pics)
                return
            }
            if (game == GameDiscs.LCS) {
                assertEquals(37, pics.keys.count { it.startsWith("weapons/") })
                org.junit.Assert.assertTrue(pics.containsKey("icons/radar_leone.png"))
                org.junit.Assert.assertTrue(pics.containsKey("icons/radar_save.png"))
                for (st in 0..9) org.junit.Assert.assertTrue("radio $st", pics.containsKey("radio/$st.png"))
                val zones = GameDiscs.extractText(iso, game).getValue("zones.txt")
                System.err.println(zones)
                for (n in listOf("Chinatown|", "Fort Staunton|", "Cochrane Dam|", "Callahan Bridge|", "Staunton Island|"))
                    org.junit.Assert.assertTrue(n, zones.contains(n))
                org.junit.Assert.assertFalse(zones, zones.contains("Liberty City|"))
                save(pics)
                return
            }
            assertEquals(9, pics.keys.count { it.startsWith("radio/") })
            val zones = GameDiscs.extractText(iso, game).getValue("zones.txt")
            if (game == GameDiscs.VICE_CITY) {
                assertEquals(48, pics.keys.count { it.startsWith("icons/") })
                org.junit.Assert.assertTrue(pics.keys.count { it.startsWith("weapons/") } >= 30)
                assertEquals(12, zones.lines().count { it.isNotBlank() })
                org.junit.Assert.assertTrue(zones, zones.contains("Ocean Beach|"))
            } else {
                assertEquals(GameDiscs.GTA3, game)
                assertEquals(13, pics.keys.count { it.startsWith("weapons/") })
                org.junit.Assert.assertTrue(pics.containsKey("icons/radar_tony.png"))
                org.junit.Assert.assertTrue(zones, zones.contains("Portland Harbor|") || zones.lines().size > 10)
                System.err.println(zones)
            }
            save(pics)
        }
    }

    private fun save(pics: Map<String, Picture>) {
        System.getenv("GAMEART_OUT")?.let { out ->
            for ((name, p) in pics) {
                val img = BufferedImage(p.width, p.height, BufferedImage.TYPE_INT_ARGB)
                img.setRGB(0, 0, p.width, p.height, p.argb, 0, p.width)
                File(out, name).also { it.parentFile.mkdirs(); ImageIO.write(img, "png", it) }
            }
        }
    }
}
