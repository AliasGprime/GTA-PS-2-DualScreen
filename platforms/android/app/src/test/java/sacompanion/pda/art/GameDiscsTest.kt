package sacompanion.pda.art

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import java.io.RandomAccessFile
import javax.imageio.ImageIO

/** Runs only with GAMEART_ISO set to a Vice City disc image; writes the pictures to GAMEART_OUT if set. */
class GameDiscsTest {
    @Test
    fun viceCityMapAndIcons() {
        val path = System.getenv("GAMEART_ISO")
        assumeTrue(path != null && File(path).isFile)
        RandomAccessFile(path, "r").use { raf ->
            val iso = IsoFs { offset, size ->
                ByteArray(size).also { raf.seek(offset); raf.readFully(it) }
            }
            assertEquals(GameDiscs.VICE_CITY, GameDiscs.gameOf(iso))
            val pics = GameDiscs.extract(iso, GameDiscs.VICE_CITY)
            val map = pics.getValue("map.png")
            assertEquals(1024, map.width)
            assertEquals(48, pics.keys.count { it.startsWith("icons/") })
            assertEquals(9, pics.keys.count { it.startsWith("radio/") })
            org.junit.Assert.assertTrue(pics.keys.count { it.startsWith("weapons/") } >= 30)
            val zones = GameDiscs.extractText(iso, GameDiscs.VICE_CITY).getValue("zones.txt")
            assertEquals(12, zones.lines().count { it.isNotBlank() })
            org.junit.Assert.assertTrue(zones, zones.contains("Ocean Beach|"))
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
