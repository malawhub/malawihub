package com.usbflashmobile

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
    private lateinit var statusText: TextView
    private lateinit var detailsText: TextView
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
        lines += "USB Mass Storage: ${massStorage?.toString() ?: "Unknown"}"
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
        lines += "Compatibility note: MTP/PTP is not USB Mass Storage. A TV may support one mode and reject another. Unknown means Android did not expose that information; it does not mean unsupported."
        detailsText.text = lines.joinToString("\n")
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
