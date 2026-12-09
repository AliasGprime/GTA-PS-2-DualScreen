package sacompanion.pda.art

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.io.RandomAccessFile
import javax.imageio.ImageIO

/** Runs only with GAMEART_ISO set to a Vice City or GTA III disc image; writes the pictures to GAMEART_OUT if set. */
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
            System.getenv("GAMEART_OUT")?.let { out ->
                for ((name, p) in pics) {
                    val img = BufferedImage(p.width, p.height, BufferedImage.TYPE_INT_ARGB)
                    img.setRGB(0, 0, p.width, p.height, p.argb, 0, p.width)
                    File(out, name).also { it.parentFile.mkdirs(); ImageIO.write(img, "png", it) }
                }
            }
        }
    }
}
