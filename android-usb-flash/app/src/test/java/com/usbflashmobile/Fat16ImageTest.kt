package com.usbflashmobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

class Fat16ImageTest {
    @Test
    fun createsAndValidatesConventionalFat16Image() {
        val image = File.createTempFile("usbflashmobile-test-", ".img")
        try {
            Fat16Image.create(image)
            assertEquals(Fat16Image.IMAGE_BYTES, image.length())
            assertEquals("FAT16 image structure is valid", Fat16Image.validate(image))

            RandomAccessFile(image, "r").use { disk ->
                val boot = ByteArray(512)
                disk.readFully(boot)
                assertEquals(0x55, boot[510].toInt() and 0xFF)
                assertEquals(0xAA, boot[511].toInt() and 0xFF)

                val firstFat = ByteArray(4)
                val secondFat = ByteArray(4)
                disk.seek(512)
                disk.readFully(firstFat)
                disk.seek(513L * 512L)
                disk.readFully(secondFat)
                assertTrue(firstFat.contentEquals(secondFat))
            }
        } finally {
            image.delete()
        }
    }

    @Test
    fun rejectsImageWithInvalidBootSignature() {
        val image = File.createTempFile("usbflashmobile-invalid-", ".img")
        try {
            Fat16Image.create(image)
            RandomAccessFile(image, "rw").use { disk ->
                disk.seek(510)
                disk.write(0)
            }
            var rejected = false
            try {
                Fat16Image.validate(image)
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertTrue("Corrupt boot signature must be rejected", rejected)
        } finally {
            image.delete()
        }
    }
}
