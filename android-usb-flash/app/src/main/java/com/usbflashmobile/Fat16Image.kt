package com.usbflashmobile

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset

/**
 * Creates a blank, conventional FAT16 disk image.
 *
 * This is an image-preparation feature only. It does not attach the image to
 * Android's USB gadget or expose it as USB Mass Storage.
 */
object Fat16Image {
    const val IMAGE_BYTES: Long = 128L * 1024L * 1024L
    private const val SECTOR_SIZE = 512
    private const val TOTAL_SECTORS = (IMAGE_BYTES / SECTOR_SIZE).toInt()
    private const val SECTORS_PER_CLUSTER = 4
    private const val RESERVED_SECTORS = 1
    private const val FAT_COUNT = 2
    private const val FAT_SECTORS = 512
    private const val ROOT_ENTRIES = 512
    private const val ROOT_SECTORS = (ROOT_ENTRIES * 32) / SECTOR_SIZE
    private const val DATA_START = RESERVED_SECTORS + FAT_COUNT * FAT_SECTORS + ROOT_SECTORS

    fun create(file: File): File {
        require(TOTAL_SECTORS - DATA_START > 0)
        RandomAccessFile(file, "rw").use { disk ->
            disk.setLength(IMAGE_BYTES)
            val boot = ByteArray(SECTOR_SIZE)
            boot[0] = 0xEB.toByte()
            boot[1] = 0x3C
            boot[2] = 0x90.toByte()
            putAscii(boot, 3, "MSWIN4.1", 8)
            put16(boot, 11, SECTOR_SIZE)
            boot[13] = SECTORS_PER_CLUSTER.toByte()
            put16(boot, 14, RESERVED_SECTORS)
            boot[16] = FAT_COUNT.toByte()
            put16(boot, 17, ROOT_ENTRIES)
            put16(boot, 19, 0) // total sectors use the 32-bit field
            boot[21] = 0xF8.toByte()
            put16(boot, 22, FAT_SECTORS)
            put16(boot, 24, 63)
            put16(boot, 26, 255)
            put32(boot, 28, 0)
            put32(boot, 32, TOTAL_SECTORS)
            boot[36] = 0x80.toByte()
            boot[38] = 0x29
            put32(boot, 39, 0x4D484230)
            putAscii(boot, 43, "USBFLASH   ", 11)
            putAscii(boot, 54, "FAT16   ", 8)
            boot[510] = 0x55
            boot[511] = 0xAA.toByte()
            disk.seek(0)
            disk.write(boot)

            // Each FAT starts with the media descriptor and two reserved entries.
            val fatHeader = byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
            val firstFatOffset = SECTOR_SIZE.toLong()
            val secondFatOffset = (1L + FAT_SECTORS) * SECTOR_SIZE
            disk.seek(firstFatOffset)
            disk.write(fatHeader)
            disk.seek(secondFatOffset)
            disk.write(fatHeader)
            disk.fd.sync()
        }
        return file
    }

    fun describe(file: File): String {
        RandomAccessFile(file, "r").use { disk ->
            val boot = ByteArray(SECTOR_SIZE)
            disk.seek(0)
            disk.readFully(boot)
            val signatureOk = boot[510] == 0x55.toByte() && boot[511] == 0xAA.toByte()
            val fsType = String(boot, 54, 8, Charset.forName("US-ASCII")).trim()
            val sectors = read32(boot, 32)
            return "Image: ${file.name}\nSize: ${file.length() / (1024 * 1024)} MiB\nFilesystem label: $fsType\nBoot signature: ${if (signatureOk) "valid" else "invalid"}\nVolume sectors: $sectors"
        }
    }

    private fun putAscii(target: ByteArray, offset: Int, value: String, length: Int) {
        val bytes = value.toByteArray(Charsets.US_ASCII)
        System.arraycopy(bytes, 0, target, offset, minOf(length, bytes.size))
    }

    private fun put16(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xFF).toByte()
        target[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }

    private fun put32(target: ByteArray, offset: Int, value: Int) {
        target[offset] = (value and 0xFF).toByte()
        target[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        target[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        target[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun read32(source: ByteArray, offset: Int): Long {
        return (source[offset].toLong() and 0xFF) or
            ((source[offset + 1].toLong() and 0xFF) shl 8) or
            ((source[offset + 2].toLong() and 0xFF) shl 16) or
            ((source[offset + 3].toLong() and 0xFF) shl 24)
    }
}
