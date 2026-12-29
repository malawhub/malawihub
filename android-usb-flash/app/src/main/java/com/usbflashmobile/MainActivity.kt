package com.usbflashmobile

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.provider.DocumentsContract
import android.database.Cursor
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    companion object {
        private const val REQUEST_STORAGE_TREE = 4102
        private const val REQUEST_EXPORT_IMAGE = 4103
        private const val IMAGE_FILE_NAME = "usbflashmobile-128m-fat16.img"
    }

    private lateinit var statusText: TextView
    private lateinit var detailsText: TextView
    private lateinit var filesText: TextView
    private lateinit var imageText: TextView
    private var selectedTreeUri: Uri? = null
    private var usbStateReceiver: BroadcastReceiver? = null
    private var lastUsbState: Intent? = null
    private var storageImage: File? = null
    private val usbStateAction = "android.hardware.usb.action.USB_STATE"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storageImage = File(filesDir, IMAGE_FILE_NAME).takeIf { it.isFile && it.length() == Fat16Image.IMAGE_BYTES }
        buildScreen()
        restoreSelectedFolder()
        registerUsbStateReceiver()
        refreshDiagnostics()
        refreshImageStatus()
    }

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(0xFFF4F7FB.toInt())
        }
        val title = TextView(this).apply {
            text = "USB FLASH MOBILE"
            textSize = 24f
            setTextColor(0xFF14233B.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Prepare phone storage for compatible USB flash-drive workflows across Android devices"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFF52627A.toInt())
            setPadding(0, 8, 0, 24)
        }
        statusText = TextView(this).apply {
            textSize = 18f
            setTextColor(0xFF14233B.toInt())
            setPadding(16, 18, 16, 18)
            setBackgroundColor(0xFFE2EAF5.toInt())
        }
        detailsText = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFF26364D.toInt())
            setPadding(4, 20, 4, 20)
        }
        val refresh = Button(this).apply {
            text = "Refresh USB diagnostics"
            setOnClickListener { refreshDiagnostics() }
        }
        val note = TextView(this).apply {
            text = "Compatibility: designed for Android 6.0+ phones. File selection and FAT16 image preparation use Android document-provider APIs. Genuine USB Mass Storage is device-specific and still needs compatible firmware/kernel support plus privileged gadget access. This app does not change USB settings or require root."
            textSize = 13f
            setTextColor(0xFF7A4B13.toInt())
            setPadding(14, 16, 14, 16)
            setBackgroundColor(0xFFFFF0D8.toInt())
        }
        page.addView(title, matchWrap())
        page.addView(subtitle, matchWrap())
        page.addView(statusText, matchWrap())
        page.addView(detailsText, matchWrap())

        page.addView(TextView(this).apply {
            text = "STORAGE IMAGE"
            textSize = 16f
            setTextColor(0xFF14233B.toInt())
            setPadding(0, 18, 0, 6)
        }, matchWrap())
        imageText = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFF26364D.toInt())
            setPadding(4, 8, 4, 12)
        }
        page.addView(imageText, matchWrap())
        page.addView(Button(this).apply {
            text = "Create blank 128 MiB FAT16 image"
            setOnClickListener { createStorageImage() }
        }, matchWrap())
        page.addView(Button(this).apply {
            text = "Export storage image"
            setOnClickListener { exportStorageImage() }
        }, matchWrap())

        page.addView(TextView(this).apply {
            text = "PHONE FILES"
            textSize = 16f
            setTextColor(0xFF14233B.toInt())
            setPadding(0, 22, 0, 6)
        }, matchWrap())
        page.addView(Button(this).apply {
            text = "Choose phone storage folder"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                startActivityForResult(intent, REQUEST_STORAGE_TREE)
            }
        }, matchWrap())
        filesText = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFF26364D.toInt())
            setPadding(4, 12, 4, 20)
            text = "No folder selected. Choose a folder to inspect its files."
        }
        page.addView(filesText, matchWrap())
        page.addView(Button(this).apply {
            text = "Copy selected folder files into image"
            setOnClickListener { importSelectedFiles() }
        }, matchWrap())
        page.addView(refresh, matchWrap())
        page.addView(note, matchWrap())
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun restoreSelectedFolder() {
        val saved = getPreferences(MODE_PRIVATE).getString("selected_tree_uri", null) ?: return
        val uri = Uri.parse(saved)
        val hasReadGrant = contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission
        }
        if (hasReadGrant) {
            selectedTreeUri = uri
            showSelectedFolder(uri)
        } else {
            getPreferences(MODE_PRIVATE).edit().remove("selected_tree_uri").apply()
            filesText.text = "The previously selected folder permission is no longer available. Choose the folder again."
        }
    }

    private fun createStorageImage() {
        try {
            val target = File(filesDir, IMAGE_FILE_NAME)
            Fat16Image.create(target)
            storageImage = target
            refreshImageStatus()
        } catch (e: Exception) {
            imageText.text = "Image creation failed: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun refreshImageStatus() {
        val image = storageImage
        imageText.text = if (image != null && image.isFile && image.length() == Fat16Image.IMAGE_BYTES) {
            try { Fat16Image.describe(image) + "\nStored privately inside this app." }
            catch (e: Exception) { "Image exists but validation failed: ${e.message}" }
        } else {
            "No storage image created yet. The app can create a blank 128 MiB FAT16 image."
        }
    }


    private fun importSelectedFiles() {
        val tree = selectedTreeUri
        if (tree == null) {
            filesText.text = "Choose a phone storage folder first."
            return
        }
        try {
            val target = File(filesDir, IMAGE_FILE_NAME)
            val report = Fat16Image.importRootFiles(contentResolver, tree, target)
            storageImage = target
            imageText.text = Fat16Image.describe(target) + "\n" + report +
                "\nStored privately inside this app. Export it to use elsewhere."
        } catch (e: Exception) {
            imageText.text = "Import failed: " + (e.message ?: e.javaClass.simpleName)
        }
    }

    private fun exportStorageImage() {
        val image = storageImage
        if (image == null || !image.isFile) {
            imageText.text = "Create the storage image first."
            return
        }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_TITLE, IMAGE_FILE_NAME)
        }
        startActivityForResult(intent, REQUEST_EXPORT_IMAGE)
    }

    private fun exportImageTo(uri: Uri) {
        val image = storageImage ?: return
        try {
            contentResolver.openOutputStream(uri, "w")?.use { output ->
                FileInputStream(image).use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not open destination")
            imageText.text = "Storage image exported successfully. Exporting does not enable USB Mass Storage."
        } catch (e: Exception) {
            imageText.text = "Export failed: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun registerUsbStateReceiver() {
        val filter = IntentFilter(usbStateAction)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refreshDiagnostics(intent)
            }
        }
        usbStateReceiver = receiver
        val stickyState = if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
        if (stickyState != null) lastUsbState = stickyState
    }

    private fun booleanExtraOrNull(intent: Intent?, key: String): Boolean? =
        if (intent?.hasExtra(key) == true) intent.getBooleanExtra(key, false) else null

    // Read-only inspection only. No sysfs/configfs writes or USB gadget changes.
    private fun inspectUsbNode(path: String): String {
        val node = File(path)
        if (!node.exists()) return "not visible (missing or access restricted)"
        if (!node.canRead()) return "present but not readable to this app"
        return try {
            if (node.isDirectory) {
                val names = node.list()?.take(20).orEmpty()
                if (names.isEmpty()) "directory readable (empty or listing blocked)"
                else "entries: " + names.joinToString(", ")
            } else {
                val value = node.readText().trim().take(240)
                if (value.isBlank()) "readable (empty)" else value
            }
        } catch (e: Exception) {
            "read failed: ${e.javaClass.simpleName}"
        }
    }

    private fun massStorageKernelConfig(): String {
        return try {
            val config = File("/proc/config.gz")
            if (!config.canRead()) return "Unknown (kernel config unavailable to app)"
            java.util.zip.GZIPInputStream(config.inputStream()).bufferedReader().use { reader ->
                val key = "CONFIG_USB_CONFIGFS_MASS_STORAGE"
                reader.lineSequence().firstOrNull {
                    it.startsWith("$key=") || it == "# $key is not set"
                } ?: "Unknown (setting not listed)"
            }
        } catch (e: Exception) {
            "Unknown (read failed: ${e.javaClass.simpleName})"
        }
    }

    private fun refreshDiagnostics(newState: Intent? = null) {
        if (newState != null) lastUsbState = newState
        val usbManager = getSystemService(Context.USB_SERVICE) as UsbManager
        val state = lastUsbState
        val connected = booleanExtraOrNull(state, "connected")
        val configured = booleanExtraOrNull(state, "configured")
        val mtp = booleanExtraOrNull(state, "mtp")
        val ptp = booleanExtraOrNull(state, "ptp")
        val massStorage = booleanExtraOrNull(state, "mass_storage")
        val adb = booleanExtraOrNull(state, "adb")
        statusText.text = when (connected) {
            true -> "USB cable connection reported by Android"
            false -> "Android reports no active USB cable connection"
            null -> "USB peripheral state is not exposed by this firmware"
        }
        val hostDevices = usbManager.deviceList.values
        val lines = mutableListOf<String>()
        lines += "ANDROID COMPATIBILITY"
        lines += "App support baseline: Android 6.0 and newer (API 23+)"
        lines += "Detected device is identified automatically; no HONOR-only settings are used."
        lines += "USB Mass Storage support depends on each phone's kernel, USB controller and firmware."
        lines += ""
        lines += "PHONE"
        lines += "Manufacturer: ${Build.MANUFACTURER}"
        lines += "Model: ${Build.MODEL}"
        lines += "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        lines += ""
        lines += "PHONE AS USB PERIPHERAL"
        lines += "Connected: ${connected?.toString() ?: "Unknown"}"
        lines += "Configured: ${configured?.toString() ?: "Unknown"}"
        lines += "MTP file transfer: ${mtp?.toString() ?: "Unknown"}"
        lines += "PTP photo transfer: ${ptp?.toString() ?: "Unknown"}"
        lines += "Android mass_storage flag: ${massStorage?.toString() ?: "Unknown"}"
        lines += "Verified MSC storage volume: Not verified"
        lines += "TV recognition: Not tested (per your instruction)"
        lines += "ADB: ${adb?.toString() ?: "Unknown"}"
        lines += ""
        lines += "USB HOST MODE DEVICES"
        lines += "Detected: ${hostDevices.size}"
        if (hostDevices.isEmpty()) lines += "None detected."
        else hostDevices.forEach { lines += "${it.deviceName} (VID ${it.vendorId}, PID ${it.productId})" }
        lines += ""
        lines += "READ-ONLY USB GADGET PROBES"
        val kernelConfig = massStorageKernelConfig()
        val legacyModule = inspectUsbNode("/sys/module/g_mass_storage")
        val configfsModule = inspectUsbNode("/sys/module/usb_f_mass_storage")
        val udcList = inspectUsbNode("/sys/class/udc")
        val configfsRoot = inspectUsbNode("/config/usb_gadget")
        val configfsMount = inspectUsbNode("/sys/kernel/config")
        lines += "Kernel MSC config: $kernelConfig"
        lines += "Legacy mass-storage module: $legacyModule"
        lines += "ConfigFS mass-storage module: $configfsModule"
        lines += "USB device controllers: $udcList"
        lines += "ConfigFS gadget root: $configfsRoot"
        lines += "ConfigFS mount: $configfsMount"
        lines += "Legacy Android USB functions: ${inspectUsbNode("/sys/class/android_usb/android0/functions")}"
        lines += "Legacy Android USB state: ${inspectUsbNode("/sys/class/android_usb/android0/state")}"
        lines += "ConfigFS gadget UDC: ${inspectUsbNode("/config/usb_gadget/g1/UDC")}"
        lines += "ConfigFS gadget configurations: ${inspectUsbNode("/config/usb_gadget/g1/configs")}"
        val kernelEnabled = kernelConfig.contains("=y") || kernelConfig.contains("=m")
        val moduleSeen = legacyModule.startsWith("entries:") || configfsModule.startsWith("entries:")
        val controllerSeen = udcList.startsWith("entries:")
        val configfsSeen = configfsRoot.startsWith("entries:") || configfsMount.startsWith("entries:")
        val readiness = when {
            kernelConfig == "CONFIG_USB_CONFIGFS_MASS_STORAGE=y" && controllerSeen && configfsSeen -> "MSC kernel support and gadget infrastructure indicators detected; privileged activation remains unverified."
            kernelEnabled && controllerSeen -> "MSC kernel option and USB controller indicators detected; gadget access and activation remain unverified."
            moduleSeen && controllerSeen -> "Mass-storage module and USB controller indicators detected; gadget access and activation remain unverified."
            else -> "Insufficient visible evidence. This does not prove MSC is unsupported; app access may be restricted."
        }
        lines += ""
        lines += "READINESS ASSESSMENT"
        lines += readiness
        lines += ""
        lines += "Missing or unreadable paths are inconclusive. Vendor kernels may use different layouts."
        lines += "MTP/PTP is not USB Mass Storage. This app has not enabled MSC."
        detailsText.text = lines.joinToString("\n")
    }

    @Deprecated("Use Activity Result APIs when modernising the UI layer")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        when (requestCode) {
            REQUEST_STORAGE_TREE -> {
                val flags = data.flags and
                    (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                try { contentResolver.takePersistableUriPermission(uri, flags) } catch (_: SecurityException) {}
                selectedTreeUri = uri
                getPreferences(MODE_PRIVATE).edit()
                    .putString("selected_tree_uri", uri.toString())
                    .apply()
                showSelectedFolder(uri)
            }
            REQUEST_EXPORT_IMAGE -> exportImageTo(uri)
        }
    }

    private fun showSelectedFolder(treeUri: Uri) {
        val treeDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocumentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val rows = mutableListOf<String>()
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(childrenUri, projection, null, null, null)
            if (cursor != null) {
                val nameIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIndex = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext()) {
                    val name = if (nameIndex >= 0) cursor.getString(nameIndex) ?: "(unnamed)" else "(unnamed)"
                    val mime = if (mimeIndex >= 0) cursor.getString(mimeIndex) ?: "unknown type" else "unknown type"
                    val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
                    val kind = if (mime == DocumentsContract.Document.MIME_TYPE_DIR) "FOLDER" else "FILE"
                    val sizeLabel = if (size >= 0L) " • $size bytes" else ""
                    rows += "[$kind] $name\n    $mime$sizeLabel"
                }
            }
            filesText.text = if (rows.isEmpty()) {
                "Folder selected, but no visible child items were returned."
            } else "Selected folder contents (top level):\n\n" + rows.joinToString("\n\n")
        } catch (e: Exception) {
            filesText.text = "Could not read this folder: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            cursor?.close()
        }
    }

    override fun onDestroy() {
        usbStateReceiver?.let {
            try { unregisterReceiver(it) } catch (_: IllegalArgumentException) {}
        }
        usbStateReceiver = null
        super.onDestroy()
    }
}
