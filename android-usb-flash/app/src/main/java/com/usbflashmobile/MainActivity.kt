package com.usbflashmobile

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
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
            text = "Turn compatible Android phones into TV-accessible storage"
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
            text = "Important: Android apps cannot independently enable USB Mass Storage. Availability depends on the phone firmware and USB gadget support. This diagnostic does not claim that the TV can already browse your files."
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
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(receiver, filter)
        }
    }

    private fun refreshDiagnostics(intent: Intent? = null) {
        val usbManager = getSystemService(Context.USB_SERVICE) as UsbManager
        val connected = intent?.getBooleanExtra("connected", false)
        val configured = intent?.getBooleanExtra("configured", false)
        val mtp = intent?.getBooleanExtra("mtp", false)
        val ptp = intent?.getBooleanExtra("ptp", false)
        val massStorage = intent?.getBooleanExtra("mass_storage", false)
        val adb = intent?.getBooleanExtra("adb", false)

        statusText.text = when {
            connected == true -> "USB cable connection reported by Android"
            connected == false -> "No active USB cable connection reported"
            else -> "Waiting for USB state information"
        }

        val hostDevices = usbManager.deviceList.values
        val lines = mutableListOf<String>()
        lines += "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}"
        lines += "Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
        lines += "USB host devices detected: ${hostDevices.size}"
        lines += ""
        lines += "Phone USB peripheral state (if exposed by firmware):"
        lines += "Connected: ${connected?.toString() ?: "Not exposed"}"
        lines += "Configured: ${configured?.toString() ?: "Not exposed"}"
        lines += "MTP: ${mtp?.toString() ?: "Not exposed"}"
        lines += "PTP: ${ptp?.toString() ?: "Not exposed"}"
        lines += "Mass Storage: ${massStorage?.toString() ?: "Not exposed"}"
        lines += "ADB: ${adb?.toString() ?: "Not exposed"}"
        lines += ""
        lines += "USB host mode and USB peripheral mode are different. A TV connected to the phone normally needs the phone to act as a USB peripheral."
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
