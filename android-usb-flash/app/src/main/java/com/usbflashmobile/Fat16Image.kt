package com.usbflashmobile

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset
import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.InputStream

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


    fun importRootFiles(resolver: ContentResolver, treeUri: Uri, file: File): String {
        val parent = file.absoluteFile.parentFile
            ?: throw IllegalArgumentException("Image destination has no parent folder")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IllegalStateException("Could not create image destination folder")
        }
        val temp = File(parent, file.name + ".importing")
        val backup = File(parent, file.name + ".previous")
        if (temp.exists() && !temp.delete()) throw IllegalStateException("Could not clear temporary image")
        if (backup.exists()) throw IllegalStateException("A previous-image recovery file exists. Preserve it before starting another import.")
        create(temp)
        try {
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        val candidates = mutableListOf<Triple<String, String, Uri>>()
        resolver.query(children, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val mime = cursor.getString(mimeCol) ?: ""
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                val name = cursor.getString(nameCol) ?: continue
                val shortName = toShortName(name) ?: continue
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idCol))
                candidates += Triple(name, shortName, docUri)
            }
        } ?: throw IllegalStateException("Could not read selected folder")

        if (candidates.size > ROOT_ENTRIES) throw IllegalArgumentException("Too many files for FAT16 root directory")
        nextFreeCluster = 2
        RandomAccessFile(temp, "rw").use { disk ->
            val usedNames = mutableSetOf<String>()
            var rootIndex = 0
            var copied = 0
            var skipped = 0
            for ((originalName, shortName, uri) in candidates) {
                if (!usedNames.add(shortName)) { skipped++; continue }
                val rootOffset = (1L + FAT_COUNT * FAT_SECTORS) * SECTOR_SIZE + rootIndex.toLong() * 32L
                val entry = ByteArray(32)
                System.arraycopy(shortName.toByteArray(Charsets.US_ASCII), 0, entry, 0, 11)
                entry[11] = 0x20
                try {
                    val result = resolver.openInputStream(uri)?.use { writeFileData(disk, it) }
                        ?: throw IllegalStateException("Cannot open " + originalName)
                    put16(entry, 26, result.second)
                    put32(entry, 28, result.first)
                    disk.seek(rootOffset)
                    disk.write(entry)
                    rootIndex++
                    copied++
                } catch (_: Exception) { skipped++ }
            }
            disk.fd.sync()
            val report = "Files copied: " + copied + "\nSkipped: " + skipped + "\nSubfolders are not copied."
            if (file.exists() && !file.renameTo(backup)) {
                throw IllegalStateException("Could not preserve the previous image")
            }
            if (!temp.renameTo(file)) {
                if (backup.exists()) backup.renameTo(file)
                throw IllegalStateException("Could not install the completed image")
            }
            if (backup.exists()) backup.delete()
            return report
        }
        } catch (e: Exception) {
            if (temp.exists()) temp.delete()
            if (!file.exists() && backup.exists()) backup.renameTo(file)
            throw e
        }
    }

    private fun writeFileData(disk: RandomAccessFile, input: InputStream): Pair<Int, Int> {
        val clusterBytes = SECTOR_SIZE * SECTORS_PER_CLUSTER
        val buffer = ByteArray(clusterBytes)
        val allocated = mutableListOf<Int>()
        val allocationStart = nextFreeCluster
        var total = 0L
        var firstCluster = 0
        var previousCluster = 0
        try {
            while (true) {
                var count = 0
                while (count < buffer.size) {
                    val n = input.read(buffer, count, buffer.size - count)
                    if (n < 0) break
                    if (n == 0) {
                        val single = input.read()
                        if (single < 0) break
                        buffer[count++] = single.toByte()
                    } else {
                        count += n
                    }
                }
                if (count == 0) break
                val cluster = allocateCluster()
                allocated += cluster
                if (firstCluster == 0) firstCluster = cluster
                if (previousCluster != 0) setFatEntry(disk, previousCluster, cluster)
                val sector = DATA_START + (cluster - 2) * SECTORS_PER_CLUSTER
                disk.seek(sector.toLong() * SECTOR_SIZE)
                disk.write(buffer, 0, count)
                if (count < clusterBytes) disk.write(ByteArray(clusterBytes - count))
                total += count
                previousCluster = cluster
                if (total > Int.MAX_VALUE) throw IllegalArgumentException("File exceeds supported size")
            }
            if (firstCluster != 0) setFatEntry(disk, previousCluster, 0xFFFF)
            return total.toInt() to firstCluster
        } catch (e: Exception) {
            // Undo every cluster allocated for this file in both FAT copies.
            allocated.forEach { cluster -> setFatEntry(disk, cluster, 0) }
            nextFreeCluster = allocationStart
            throw e
        }
    }

    private var nextFreeCluster = 2
    private fun allocateCluster(): Int {
        val maxClusters = (TOTAL_SECTORS - DATA_START) / SECTORS_PER_CLUSTER
        if (nextFreeCluster >= maxClusters + 2) throw IllegalStateException("Storage image is full")
        return nextFreeCluster++
    }

    private fun setFatEntry(disk: RandomAccessFile, cluster: Int, value: Int) {
        val offset = cluster.toLong() * 2L
        for (copy in 0 until FAT_COUNT) {
            val fatOffset = (RESERVED_SECTORS.toLong() + copy.toLong() * FAT_SECTORS) * SECTOR_SIZE + offset
            disk.seek(fatOffset)
            disk.write(value and 0xFF)
            disk.write((value ushr 8) and 0xFF)
        }
    }

    private fun toShortName(name: String): String? {
        val clean = name.uppercase().replace(Regex("[^A-Z0-9._-]"), "_")
        val dot = clean.lastIndexOf('.')
        val basePart = if (dot > 0) clean.substring(0, dot) else clean
        val extPart = if (dot > 0) clean.substring(dot + 1) else ""
        if (basePart.isBlank()) return null
        return basePart.take(8).padEnd(8, ' ') + extPart.take(3).padEnd(3, ' ')
    }

    fun validate(file: File): String {
        require(file.isFile) { "Image file does not exist" }
        require(file.length() == IMAGE_BYTES) { "Unexpected image size" }
        RandomAccessFile(file, "r").use { disk ->
            val boot = ByteArray(SECTOR_SIZE)
            disk.seek(0)
            disk.readFully(boot)
            require(boot[510] == 0x55.toByte() && boot[511] == 0xAA.toByte()) {
                "Invalid FAT boot-sector signature"
            }
            require(read16(boot, 11) == SECTOR_SIZE) { "Invalid bytes-per-sector value" }
            require((boot[13].toInt() and 0xFF) == SECTORS_PER_CLUSTER) { "Invalid sectors-per-cluster value" }
            require(read16(boot, 14) == RESERVED_SECTORS) { "Invalid reserved-sector count" }
            require((boot[16].toInt() and 0xFF) == FAT_COUNT) { "Invalid FAT copy count" }
            require(read16(boot, 17) == ROOT_ENTRIES) { "Invalid root-directory entry count" }
            require(read16(boot, 22) == FAT_SECTORS) { "Invalid FAT size" }
            require(read32(boot, 32) == TOTAL_SECTORS.toLong()) { "Invalid total-sector count" }
            require(String(boot, 54, 8, Charsets.US_ASCII).trim() == "FAT16") { "Filesystem is not FAT16" }
            val firstFat = ByteArray(4)
            val secondFat = ByteArray(4)
            disk.seek(SECTOR_SIZE.toLong())
            disk.readFully(firstFat)
            disk.seek((1L + FAT_SECTORS) * SECTOR_SIZE)
            disk.readFully(secondFat)
            require(firstFat.contentEquals(secondFat)) { "FAT copies do not match" }
            require(firstFat.contentEquals(byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))) {
                "FAT reserved entries are invalid"
            }
            val dataClusters = (TOTAL_SECTORS - DATA_START) / SECTORS_PER_CLUSTER
            require(dataClusters in 4085..65524) { "Cluster count is outside FAT16 limits" }
        }
        return "FAT16 image structure is valid"
    }

    fun describe(file: File): String {
        val validation = validate(file)
        RandomAccessFile(file, "r").use { disk ->
            val boot = ByteArray(SECTOR_SIZE)
            disk.seek(0)
            disk.readFully(boot)
            val signatureOk = boot[510] == 0x55.toByte() && boot[511] == 0xAA.toByte()
            val fsType = String(boot, 54, 8, Charset.forName("US-ASCII")).trim()
            val sectors = read32(boot, 32)
            return "$validation\nImage: ${file.name}\nSize: ${file.length() / (1024 * 1024)} MiB\nFilesystem label: $fsType\nBoot signature: ${if (signatureOk) "valid" else "invalid"}\nVolume sectors: $sectors"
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

    private fun read16(source: ByteArray, offset: Int): Int =
        (source[offset].toInt() and 0xFF) or ((source[offset + 1].toInt() and 0xFF) shl 8)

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
