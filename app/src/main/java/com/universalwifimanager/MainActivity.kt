package com.universalwifimanager

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.Formatter
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.net.InetAddress
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var scanResultText: TextView

    private val navy = 0xFF101827.toInt()
    private val panel = 0xFF1B2738.toInt()
    private val accent = 0xFF36C5F0.toInt()
    private val white = 0xFFF4F7FB.toInt()
    private val muted = 0xFFB7C2D0.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 40)
            setBackgroundColor(navy)
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(navy)
            addView(root)
        }
        setContentView(scroll)
        requestNeededPermissions()
        render()
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        render()
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        if (needed.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toTypedArray(), 101)
        }
    }

    private fun isLocationEnabled(): Boolean {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    private fun render() {
        root.removeAllViews()
        text("UNIVERSAL", 13, accent, true)
        text("WiFi Manager", 30, white, true)
        text("Your network, in one clean dashboard.", 14, muted, false)
        space(24)

        card("CONNECTED NETWORK", wifiInfo()) {
            if (!isLocationEnabled()) {
                actionButton(this, "Enable Phone Location (Required for SSID)") {
                    startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                }
            }
        }
        space(20)

        card("QUICK TOOLS", "") {
            actionButton(this, "Open Router Admin Page") { openRouterAdmin() }
            actionButton(this, "Android WiFi Settings") { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
            actionButton(this, "Refresh Network Details") { render() }
        }
        space(20)

        card("ACTIVE DEVICES ON WIFI", "Scan your local subnet to find connected phones, PCs, and routers.") {
            scanResultText = TextView(this@MainActivity).apply {
                text = "Tap 'Scan Connected Devices' to start."
                textSize = 14f
                setTextColor(muted)
                setPadding(0, 12, 0, 12)
            }
            addView(scanResultText)
            actionButton(this, "Scan Connected Devices") { scanSubnetDevices() }
            actionButton(this, "Check Gateway Ping") { gatewayCheck() }
        }
        space(20)

        card("ROUTER CONTROLS", "Password/SSID changes, device blocking, and reboot happen inside your router's admin portal.") {
            actionButton(this, "Launch Router Portal") { openRouterAdmin() }
        }
        space(20)
        text("Privacy: All scans run locally on your device.", 12, muted, false)
    }

    @Suppress("DEPRECATION")
    private fun wifiInfo(): String {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNet = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(activeNet)
        val isWifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val connection = wm.connectionInfo
        val ip = if (connection.ipAddress != 0) Formatter.formatIpAddress(connection.ipAddress) else "Unavailable"
        val rawSsid = connection.ssid?.removePrefix("\"")?.removeSuffix("\"")
        val ssid = when {
            !isWifiConnected -> "Not connected to WiFi"
            !isLocationEnabled() -> "Turn ON phone GPS/Location to view"
            rawSsid.isNullOrBlank() || rawSsid == "<unknown ssid>" -> "Permission required (Grant Location)"
            else -> rawSsid
        }

        val gatewayInt = wm.dhcpInfo.gateway
        val gateway = if (gatewayInt != 0) Formatter.formatIpAddress(gatewayInt) else "Unavailable"
        val freq = if (connection.frequency > 0) "${connection.frequency} MHz" else "Unavailable"
        val rssi = connection.rssi
        val bars = if (Build.VERSION.SDK_INT >= 30) wm.calculateSignalLevel(rssi) else WifiManager.calculateSignalLevel(rssi, 5)
        val maxBars = if (Build.VERSION.SDK_INT >= 30) wm.maxSignalLevel else 4

        val statusLabel = if (isWifiConnected) {
            "Connected"
        } else if (wm.isWifiEnabled) {
            "WiFi On (Disconnected)"
        } else {
            "WiFi Disabled"
        }

        return buildString {
            appendLine("Status: $statusLabel")
            appendLine("SSID: $ssid")
            appendLine("Device IP: $ip")
            appendLine("Router/Gateway: $gateway")
            appendLine("Frequency: $freq")
            appendLine("Signal: $rssi dBm ($bars/$maxBars)")
            append("Link speed: ${connection.linkSpeed} Mbps")
        }
    }

    @Suppress("DEPRECATION")
    private fun scanSubnetDevices() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val ipInt = wm.connectionInfo.ipAddress
        if (ipInt == 0) {
            scanResultText.text = "Connect to WiFi first to scan devices."
            return
        }
        val myIp = Formatter.formatIpAddress(ipInt)
        val prefix = myIp.substringBeforeLast(".")
        scanResultText.text = "Scanning $prefix.1 - $prefix.254 ... (takes ~5 seconds)"

        val executor = Executors.newFixedThreadPool(32)
        val found = java.util.Collections.synchronizedList(mutableListOf<String>())

        Thread {
            for (i in 1..254) {
                val host = "$prefix.$i"
                executor.execute {
                    try {
                        val addr = InetAddress.getByName(host)
                        if (addr.isReachable(350)) {
                            val label = if (host == myIp) "$host (This Phone)" else host
                            found.add(label)
                        }
                    } catch (_: Exception) { }
                }
            }
            executor.shutdown()
            while (!executor.isTerminated) {
                Thread.sleep(200)
            }
            val sorted = found.sortedBy { it.substringBefore(" ").substringAfterLast(".").toIntOrNull() ?: 0 }
            runOnUiThread {
                scanResultText.text = if (sorted.isEmpty()) {
                    "No responding devices found."
                } else {
                    "Found ${sorted.size} active device(s):\n• " + sorted.joinToString("\n• ")
                }
            }
        }.start()
    }

    @Suppress("DEPRECATION")
    private fun openRouterAdmin() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val gateway = wm.dhcpInfo.gateway
        val ip = if (gateway != 0) Formatter.formatIpAddress(gateway) else "192.168.1.1"
        val url = "http://$ip"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Could not open router page: $url", Toast.LENGTH_LONG).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun gatewayCheck() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val gatewayInt = wm.dhcpInfo.gateway
        val ip = if (gatewayInt != 0) Formatter.formatIpAddress(gatewayInt) else null
        if (ip == null) {
            AlertDialog.Builder(this).setTitle("Gateway Check")
                .setMessage("Gateway unavailable. Connect to WiFi first.")
                .setPositiveButton("OK", null).show()
            return
        }
        Thread {
            val reachable = try { InetAddress.getByName(ip).isReachable(1000) } catch (_: Exception) { false }
            runOnUiThread {
                AlertDialog.Builder(this)
                    .setTitle("Gateway Check")
                    .setMessage("Gateway IP: $ip\nReachable: ${if (reachable) "YES (Online)" else "No response to ping"}")
                    .setPositiveButton("Open Admin") { _, _ -> openRouterAdmin() }
                    .setNegativeButton("Close", null)
                    .show()
            }
        }.start()
    }

    private fun card(title: String, body: String, content: (LinearLayout.() -> Unit)? = null) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(panel)
        }
        textInto(box, title, 12, accent, true)
        if (body.isNotBlank()) textInto(box, body, 15, white, false)
        content?.invoke(box)
        root.addView(box, LinearLayout.LayoutParams(-1, -2))
    }

    private fun actionButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = label
            setTextColor(white)
            setBackgroundColor(0xFF2C3D53.toInt())
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 })
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean) = textInto(root, value, size, color, bold)

    private fun textInto(parent: LinearLayout, value: String, size: Int, color: Int, bold: Boolean) {
        val tv = TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.START
            setPadding(0, 6, 0, 10)
        }
        parent.addView(tv, LinearLayout.LayoutParams(-1, -2))
    }

    private fun space(px: Int) {
        root.addView(View(this), LinearLayout.LayoutParams(1, px))
    }
}