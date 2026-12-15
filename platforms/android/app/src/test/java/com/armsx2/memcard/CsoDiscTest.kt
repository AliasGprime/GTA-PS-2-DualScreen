package com.armsx2.memcard

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import sacompanion.pda.art.GameDiscs
import sacompanion.pda.art.IsoFs
import java.io.File
import java.io.RandomAccessFile

/**
 * Checks the CSO / ZSO reader against the plain image it was made from: CSO_TEST_ISO names the .iso, CSO_TEST_IMAGES
 * its compressed copies ('|'-separated). Skipped without them: the images are the user's own games and never live in
 * the repository.
 */
class CsoDiscTest {
    private fun open(path: String): DiscImage {
        val raf = RandomAccessFile(File(path), "r")
        return DiscImage.open(ChannelSource(raf.channel) { raf.close() }) ?: error("$path: not a readable disc")
    }

    @Test
    fun readsAsThePlainImage() {
        val isoPath = System.getenv("CSO_TEST_ISO")
        val images = System.getenv("CSO_TEST_IMAGES")?.split('|')?.filter { it.isNotBlank() }.orEmpty()
        assumeTrue(isoPath != null && images.isNotEmpty())
        open(isoPath!!).use { iso ->
            val isoFs = IsoFs { o, s -> iso.readBytes(o, s).copyOf(s) }
            for (path in images) open(path).use { cso ->
                assertTrue("$path: ${cso::class.simpleName}", cso is CsoDisc)
                assertEquals(iso.sectorCount, cso.sectorCount)
                // random ranges across the disc, some across block boundaries
                val rnd = java.util.Random(7)
                val total = iso.sectorCount * DiscImage.SECTOR
                repeat(400) {
                    val len = 1 + rnd.nextInt(64 * 1024)
                    val pos = (rnd.nextDouble() * (total - len)).toLong()
                    assertArrayEquals("$path at $pos", iso.readBytes(pos, len), cso.readBytes(pos, len))
                }
                // what the launcher and the PDA read: the serial, the program's CRC, the zones and their names
                val fs = IsoFs { o, s -> cso.readBytes(o, s).copyOf(s) }
                val serial = GameDiscs.serial(fs)
                assertEquals(GameDiscs.serial(isoFs), serial)
                val elf = fs.readFile(fs.find("/" + serial!!)!!)
                var crc = 0
                var i = 0
                while (i + 3 < elf.size) {
                    crc = crc xor ((elf[i].toInt() and 0xFF) or ((elf[i + 1].toInt() and 0xFF) shl 8) or
                        ((elf[i + 2].toInt() and 0xFF) shl 16) or ((elf[i + 3].toInt() and 0xFF) shl 24))
                    i += 4
                }
                val game = GameDiscs.gameOf(fs)!!
                assertEquals(GameDiscs.extractText(isoFs, game), GameDiscs.extractText(fs, game))
                println("CSO ${File(path).name}: $serial ${"%08X".format(crc)} $game, ${cso.bytesRead} bytes read")
            }
        }
    }
}
