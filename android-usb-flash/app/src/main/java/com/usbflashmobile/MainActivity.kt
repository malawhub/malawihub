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
    companion object { private const val REQUEST_STORAGE_TREE = 4102 }
    private lateinit var statusText: TextView
    private lateinit var detailsText: TextView
    private lateinit var filesText: TextView
    private var selectedTreeUri: Uri? = null
    private var usbStateReceiver: BroadcastReceiver? = null
    private var lastUsbState: Intent? = null

    private val usbStateAction = "android.hardware.usb.action.USB_STATE"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        registerUsbStateReceiver()
        refreshDiagnostics()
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
            text = "Make compatible Android phones appear as USB storage"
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
            text = "Goal: the TV should detect the phone like a normal USB flash drive. This first version only measures what Android exposes. Enabling true USB Mass Storage may require manufacturer firmware or system-level support; an ordinary app cannot safely override that restriction."
            textSize = 13f
            setTextColor(0xFF7A4B13.toInt())
            setPadding(14, 16, 14, 16)
            setBackgroundColor(0xFFFFF0D8.toInt())
        }

        page.addView(title, matchWrap())
        page.addView(subtitle, matchWrap())
        page.addView(statusText, matchWrap())
        page.addView(detailsText, matchWrap())

        val chooseFolder = Button(this).apply {
            text = "Choose phone storage folder"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                startActivityForResult(intent, REQUEST_STORAGE_TREE)
            }
        }
        page.addView(chooseFolder, matchWrap())

        filesText = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFF26364D.toInt())
            setPadding(4, 12, 4, 20)
            text = "No folder selected. Choose a folder to inspect its files."
        }
        page.addView(filesText, matchWrap())
        page.addView(refresh, matchWrap())
        page.addView(note, matchWrap())

        val scroll = ScrollView(this).apply { addView(page) }
        setContentView(scroll)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun registerUsbStateReceiver() {
        val filter = IntentFilter(usbStateAction)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refreshDiagnostics(intent)
            }
        }
        usbStateReceiver = receiver

        // USB_STATE is a protected Android system broadcast. Keep the receiver
        // registered only while this Activity is alive and read its sticky state.
        val stickyState = if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
        if (stickyState != null) {
            lastUsbState = stickyState
        }
    }

    private fun booleanExtraOrNull(intent: Intent?, key: String): Boolean? {
        return if (intent?.hasExtra(key) == true) {
            intent.getBooleanExtra(key, false)
        } else {
            null
        }
    }


    // Read-only inspection only. The app never writes to sysfs/configfs or changes
    // USB gadget settings; those operations are privileged and device-specific.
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

    // Read-only kernel configuration check. Access may be restricted on stock Android.
    private fun massStorageKernelConfig(): String {
        return try {
            val config = File("/proc/config.gz")
            if (!config.canRead()) return "Unknown (kernel config unavailable to app)"
            java.util.zip.GZIPInputStream(config.inputStream()).bufferedReader().use { reader ->
                val key = "CONFIG_USB_CONFIGFS_MASS_STORAGE"
                val line = reader.lineSequence().firstOrNull {
                    it.startsWith("$key=") || it == "# $key is not set"
                }
                line ?: "Unknown (setting not listed)"
            }
        } catch (e: Exception) {
            "Unknown (read failed: ${e.javaClass.simpleName})"
        }
    }

    private fun refreshDiagnostics(newState: Intent? = null) {
        if (newState != null) {
            lastUsbState = newState
        }

        val usbManager = getSystemService(Context.USB_SERVICE) as UsbManager
        val state = lastUsbState
        val connected = booleanExtraOrNull(state, "connected")
        val configured = booleanExtraOrNull(state, "configured")
        val mtp = booleanExtraOrNull(state, "mtp")
        val ptp = booleanExtraOrNull(state, "ptp")
        val massStorage = booleanExtraOrNull(state, "mass_storage")
        val adb = booleanExtraOrNull(state, "adb")

        statusText.text = when {
            connected == true -> "USB cable connection reported by Android"
            connected == false -> "Android reports no active USB cable connection"
            else -> "USB peripheral state is not exposed by this firmware"
        }

        val hostDevices = usbManager.deviceList.values
        val lines = mutableListOf<String>()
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
        lines += "TV recognition: Not verified by app"
        lines += "ADB: ${adb?.toString() ?: "Unknown"}"
        lines += ""
        lines += "DEVICES CONNECTED TO PHONE IN USB HOST MODE"
        lines += "Detected: ${hostDevices.size}"
        if (hostDevices.isEmpty()) {
            lines += "None. This is separate from the phone acting as storage for a TV."
        } else {
            hostDevices.forEach { device ->
                lines += "${device.deviceName} (VID ${device.vendorId}, PID ${device.productId})"
            }
        }
        lines += ""
        lines += ""
        lines += "READ-ONLY USB GADGET CAPABILITY PROBES"
        lines += "Kernel MSC config: ${massStorageKernelConfig()}"
        lines += "/sys/class/android_usb/android0/functions: ${inspectUsbNode("/sys/class/android_usb/android0/functions")}"
        lines += "/sys/class/android_usb/android0/state: ${inspectUsbNode("/sys/class/android_usb/android0/state")}"
        lines += "/config/usb_gadget/g1/UDC: ${inspectUsbNode("/config/usb_gadget/g1/UDC")}"
        lines += "/config/usb_gadget/g1/configs: ${inspectUsbNode("/config/usb_gadget/g1/configs")}"
        lines += ""
        lines += "These probes only read standard Linux Android USB gadget nodes. Missing or unreadable paths are inconclusive; vendor kernels use different layouts and Android security may block access."
        lines += ""
        lines += "Compatibility note: MTP/PTP is not USB Mass Storage. A TV may support one mode and reject another. Unknown means Android did not expose that information; it does not mean unsupported."
        detailsText.text = lines.joinToString("\n")
    }


    @Deprecated("Use Activity Result APIs when modernising the UI layer")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_STORAGE_TREE || resultCode != RESULT_OK) return
        val treeUri = data?.data ?: return
        val takeFlags = data.flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        try {
            contentResolver.takePersistableUriPermission(treeUri, takeFlags)
        } catch (_: SecurityException) {
            // Some document providers grant a transient read permission only.
        }
        selectedTreeUri = treeUri
        showSelectedFolder(treeUri)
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
                    val sizeLabel = if (size >= 0L) " • ${size} bytes" else ""
                    rows += "[$kind] $name\n    $mime$sizeLabel"
                }
            }
            filesText.text = if (rows.isEmpty()) {
                "Folder selected, but no visible child items were returned by its document provider."
            } else {
                "Selected folder contents (top level):\n\n" + rows.joinToString("\n\n")
            }
        } catch (e: Exception) {
            filesText.text = "Could not read this folder: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            cursor?.close()
        }
    }

    override fun onDestroy() {
        usbStateReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        usbStateReceiver = null
        super.onDestroy()
    }
}
