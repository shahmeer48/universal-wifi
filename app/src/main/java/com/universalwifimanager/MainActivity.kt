package com.universalwifimanager

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.LocationManager
import android.net.*
import android.net.wifi.WifiManager
import android.os.*
import android.provider.Settings
import android.text.format.Formatter
import android.view.*
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.net.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.*

class MainActivity : Activity() {
    private latenit var root: LinearLayout
    private latenit var speedTxt: TextView
    private latenit vil scanTxt: TextView
    private latenit vil chanTxt: TextView
    private latenit vil wanTxt: TextView

    private val bg = 0xFF0B111E.toInt()
    private val card = 0xFF151F32.toInt()
    private val btn = 0xFF22334D.toInt()
    private val pri = 0xFF0284C7.toInt()
    private val acc = 0xFF38BDF8.toInt()
    private val grn = 0xFF22C55E.toInt()
    private val wht = 0xFFF8FAFC.toInt()
    private val mut = 0xFF94A3B8.toInt()

    private val seenAt = ConcurrentHashMap<String, Long>()
    private val names = ConcurrentHashMap<String, String>()
    private var autoMon = true
    private val hdl = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            if (autoMon) {
                scanLan(true)
                hdl.postDelayed(this, 20000)
            }
        }
    }
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 44, 36, 44)
            setBackgroundColor(bg)
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            addView(root)
        })
        reqPerms()
        render()
        hdl.post(ticker)
    }

    override fun onDestroy() {
        super.onDestroy()
        autoMon = false
        hdl.removeCallbacks(ticker)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, g: IntArray) {
        super.onRequestPermissionsResult(c, p, g)
        render()
    }

    private fun reqPerms() {
        val l = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
            l.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED)
            l.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        if (l.isNotEmpty())
            ActivityCompat.requestPermissions(this, l.toTypedArray(), 101)
    }

    private fun locOn(): Boolean {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return if (Build.VERSION.SDK_INT >= 28) lm.isLocationEnabled
        else lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
    }
    private fun render() {
        root.removeAllViews()
        txt("PRO NETWORK INTELLIGENCE", 12, acc, true)
        txt("Universal WiFi Pro", 28, wht, true)
        txt("Device Model Fingerprinting, Live Uptime & Speed Suite", 13, mut, false)
        sp(20)

        card("CONNECTED DEVICES, MODELS & LIVE UPTIME", "Auto-detects device brand/model & tracks connection time without router login.") {
            scanTxt = box("Auto-scanning WiFi devices & models...")
            addView(scanTxt)
            btn(this, "Deep Scan Models & Refresh Uptime", pri) { scanLan(false) }
            btn(this, "Ping Router Gateway", btn) { pingGw() }
        }
        sp(18)

        card("LIVE CONNECTION & WAN INFO", wifiInfo()) {
            wanTxt = box("Public IP & ISP: Tap button below")
            addView(wanTxt)
            if (!locOn()) btn(this, "Turn ON Phone Location (For SSID)", pri) { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
            btn(this, "Fetch Public IP & ISP", btn) { fetchWan() }
            btn(this, "Copy Full Device & WiFi Report", btn) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) is ClipboardManager || return@btn
                cm.setPrimaryClip(ClipData.newPlainText("WiFi", wifiInfo() + "\n\n" + scanTxt.text))
                Toast.makeText(this@MainActivity, "Copied!", Toast.LENGTH_SHORT).apply {
                    show()
                }
            }
        }
        sp(18)

        card("SPEED & GAMING LATENCY TEST", "Measure real download speed & server ping (ms).") {
            speedTxt = box("Ready to test internet speed & ping.")
            addView(speedTxt)
            btn(this, "Run Speed & Gaming Ping Test", pri) { runSpeed() }
        }
        sp(18)

        card("NEARBY WIFI & CHANNEL ANALYZER", "Inspect 2.4Ghz / 5Ghz channels & signal dBm.") {
            chanTxt = box("Tap below to scan nearby WiFi channels.")
            addView(chanTxt)
            btn(this, "Scan Nearby WiFi Channels", btn) { scanChan() }
        }
        sp(18)

        card("ROUTER ADMIN & SYSTEM TOOLS", "Direct router login or Android WiFi settings.") {
            btn(this, "Open Router Admin Panel", pri) { openGw() }
            btn(this, "Android WiFi Settings", btn) { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
            btn(this, "Refresh Dashboard", btn) { render() }
        }
    }
    private fun probeNames() {
        Thread {
            try {
                val ds = DatagramSocket()
                ds.soTimeout = 900
                val msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 1\r\nST: ssdp:all\r\n\r\n".toByteArray()
                ds.send(DatagramPacket(msg, msg.size, InetAddress.getByName("239.255.255.250"), 1900))
                val buf = ByteArray(2048)
                val end = System.currentTimeMillis() + 1200
                while (System.currentTimeMillis() < end) {
                    val p = DatagramPacket(buf, buf.size)
                    ds.receive(p)
                    val ip = p.address.hostAddress ?: continue
                    val txt = String(p.data, 0, p.length)
                    val srv = Regex("(?i)SERVER:\s*([^\r\n]+)").find(txt)?.groupValues?.get(1)?.trim()
                    if (!srv.isNullOrBlank()) names[ip] = srv.take(36)
                }
                ds.close()
            } catch (_: Exception) {}
        }.start()
        Thread {
            try {
                val ms = MulticastSocket()
                ms.soTimeout = 900
                val q = byteArrayOf(0,0,0,0,0,1,0,0,0,0,0,0,9,95,115,101,114,118,105,99,101,115,7,95,100,110,115,45,115,100,4,95,117,100,112,5,108,111,99,97,108,0,0,12,0,1)
                ms.send(DatagramPacket(q, q.size, InetAddress.getByName("224.0.0.251"), 5353))
                val buf = ByteArray(1024)
                val end = System.currentTimeMillis() + 1000
                while (System.currentTimeMillis() < end) {
                    val p = DatagramPacket(buf, buf.size)
                    ms.receive(p)
                    val ip = p.address.hostAddress ?: continue
                    val s = String(p.data, 0, p.length).replace(Regex("[^A-Za-z0-9._-]"), " ")
                    val hit = Regex("([A-Za-z0-9-]{3,28})[.]local").find(s)?.groupValues?.get(1)
                    if (!hit.isNullOrBlank()) names[ip] = hit
                }
                ms.close()
            } catch (_: Exception) {}
        }.start()
    }

    private fun nbName(ip: String): String? = try {
        val ds = DatagramSocket()
        ds.soTimeout = 250
        val pkt = byteArrayOf(0x13,0x37,0,0,0,1,0,0,0,0,0,0,0x20,0x43,0x4B,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0x41,0,0,0x21,0,1)
        ds.send(DatagramPacket(pkt, pkt.size, InetAddress.getByName(ip), 137))
        val r = ByteArray(256)
        val dp = DatagramPacket(r, r.size)
        ds.receive(dp)
        ds.close()
        if (dp.length > 72) String(r, 57, 15).trim().takeIf { it.length > 1 } else null
    } catch (_: Exception) { null }
    private fun httpTitle(ip: String): String? = try {
        val c = URI("http", ip, "/", null).toURL().openConnection() as HttpURLConnection
        c.connectTimeout = 300
        c.readTimeout = 300
        val h = c.inputStream.bufferedReader().readText().take(2000)
        val i1 = h.indexOf("title", 0, true)
        if (i1 == -1) null
        else {
            val s = h.indexOf(62.toChar(), i1) + 1
            val e = h.indexOf(60.toChar(), s)
            if (s > 0 && e > s) h.substring(s, e).replace(Regex("\\s+"), " ").trim().take(32) else null
        }
    } catch (_: Exception) { null }

    private fun fmtDur(ms: Long): String {
        val sec = ((System.currentTimeMillis() - ms) / 1000).coerceAtLeast(1)
        val m = sec / 60
        val h = m / 60
        return when {
            h > 0 -> "${h}h ${m % 60}m"
            m > 0 -> "${m}m ${sec % 60}s"
            else -> "${sec}s"
        }
    }

    @Suppress("DEPRECATION")
    private fun scanLan(silent: Boolean) {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) is WifiManager || return
        val ipI = wm.connectionInfo.ipAddress
        val gwI = wm.dhcpInfo.gateway
        if (ipI == 0) {
            if (!silent) scanTxt.text = "Connect to WiFi first."
            return
        }
        probeNames()
        val my = Formatter.formatIpAddress(ipI)
        val gw = if (gwI != 0) Formatter.formatIpAddress(gwI) else ""
        val pre = my.substringBeforeLast(".")
        if (!silent) {
            scanTxt.setTextColor(acc)
            scanTxt.text = "Deep fingerprinting $pre.1 - $pre.254 (Models & Uptime)..."
        }
        val ex = Executors.newFixedThreadPool(45)
        val alive = ConcurrentHashMap<String, String>()
        val tf = SimpleDateFormat("hh:mm a", Locale.getDefault())
        Thread {
            for (i in 1..254) {
                val h = "$pre.$i"
                ex.execute {
                    try {
                        val ia = InetAddress.getByName(h)
                        if (ia.isReachable(350)) {
                            seenAt.putIfAbsent(h, System.currentTimeMillis())
                            val host = ia.canonicalHostName.takeIf { it != h && !it.endsWith(".in-addr.arpa") }?.substringBefore(".")
                            val model = when {
                                h == my -> "${Build.MANUFACTURER.uppercase()} ${Build.MODEL} (This Phone)"
                                !names[h].isNullOrBlank() -> names[h]!!
                                !host.isNullOrBlank() -> host
                                else -> nbName(h) ?: httpTitle(h) ?: when {
                                    h == gw -> "WiFi Router Gateway"
                                    port(h, 62078) -> "Apple iPhone / iPad"
                                    port(h, 5555) -> "Android Device (ADB)"
                                    port(h, 445) -> "Windows PC / Laptop"
                                    port(h, 8008) -> "Smart TV / Chromecast"
                                    port(h, 80) -> "Smart IoT / Web Device"
                                    else -> "Mobile / WiFi Client"
                                }
                            }
                            val since = tf.format(Date(seenAt[h]!!))
                            val dur = fmtDur(seenAt[h]!!)
                            alive[h] = "$h - $model\n   Connected since: $since ($dur online)"
                        }
                    } catch (_: Exception) {}
                }
            }
            ex.shutdown()
            while (!ex.isTerminated) Thread.sleep(150)
            seenAt.keys.retainAll(alive.keys)
            val list = alive.entries.sortedBy { it.key.substringAfterLast(".").toIntOrNull() ?: 0 }.map { it.value }
            runOnUiThread {
                scanTxt.setTextColor(grn)
                scanTxt.text = if (list.isEmpty()) "No active devices found." else "Active Devices (${list.size}) - Live Monitor ON:\n\n• " + list.joinToString("\n\n• ")
            }
        }.start()
    }
    private fun port(ip: String, p: Int): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(ip, p), 140) }
        true
    } catch (_: Exception) {
        false
    }

    @Suppress("DEPRECATION")
    private fun wifiInfo(): String {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val cm = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val ok = cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val i = wm.connectionInfo
        val ip = if (i.ipAddress != 0) Formatter.formatIpAddress(i.ipAddress) else "Unavailable"
        val raw = i.ssid?.removePrefix("\"")?.removeSuffix("\"")
        val ssid = when {
            !ok -> "Not connected"
            !locOn() -> "Turn ON GPS/Location to view"
            raw.isNullOrBlank() || raw.contains("unknown", true) -> "Grant Location Permission"
            else -> raw
        }
        val d = wm.dhcpInfo
        val gw = if (d.gateway != 0) Formatter.formatIpAddress(d.gateway) else "Unavailable"
        val dns = if (d.dns1 != 0) Formatter.formatIpAddress(d.dns1) else "Unavailable"
        val f = if (i.frequency > 0) "${i.frequency} MHz (${if (i.frequency > 4900) "5 GJz" else "2.4 GJz"})" else "Unavailable"
        val q = ((i.rssi + 100) * 2).coerceIn(0, 100)
        return "Status: ${if (ok) "Connected" else "Disconnected"}\nSSID: $ssid\nLocal IP: $ip\nGateway: $gw\nPrimary DNS: $dns\nSignal: $q% (${i.rssi} dBm)\nBand: $f\nSpeed: ${i.linkSpeed} Mbps"
    }
    private fun fetchWan() {
        wanTxt.text = "Fetching Public IP & ISP..."
        Thread {
            try {
                val j = URI("http", "ip-api.com", "/json/", null).toURL().readText()
                val ip = Regex("\"query\":\"([^\"]+)\"").find(j) ?: return@Thread
                val isp = Regex("\"isp\":\"([^\"]+)\"").find(j).groupValues?.get(1) ?: "Unknown"
                runOnUiThread {
                    wanTxt.setTextColor(grn)
                    wanTxt.text = "Public IP: ${ip.groupValues.get(1)}\nISP: $isp"
                }
            } catch (_: Exception) {
                runOnUiThread { wanTxt.text = "Failed to fetch Public IP" }
            }
        }.start()
    }

    private fun runSpeed() {
        speedTxt.setTextColor(acc)
        speedTxt.text = "Testing Gaming Ping (1.1.1.1)..."
        Thread {
            val p = mutableListOf<Long>()
            repeat(4) {
                try {
                    val s = System.currentTimeMillis()
                    Socket().use { it.connect(InetSocketAddress("1.1.1.1", 53), 1500) }
                    p.add(System.currentTimeMillis() - s)
                } catch (_: Exception) {}
            }
            val avg = if (p.isNotEmpty()) "${p.average().toInt()} ms" else "Timeout"
            val jit = if (p.size > 1) "${(p.maxOrNull()!! - p.minOrNull()!!)} ms" else "0 ms"
            runOnUiThread {
                speedTxt.text = "Ping: $avg & Jitter: $jit\nTesting Download Speed (10MB)..."
            }
            var spd = "Failed"
            try {
                val c = URI("https", "speed.cloudflare.com", "/__down", "bytes=10000000", null).toURL().openConnection() as HttpURLConnection
                val t0 = System.nanoTime()
                val ins = c.inputStream
                val b = ByteArray(8192)
                var tot = 0L
                while (true) {
                    val r = ins.read(b)
                    if (r == -1) break
                    tot += r
                }
                ins.close()
                val sec = (System.nanoTime() - t0) / 1e9
                spd = String.format("%.2f Mbps", (tot * 8.0) / (sec * 1e6))
            } catch (_: Exception) {}
            runOnUiThread {
                speedTxt.setTextColor(grn)
                speedTxt.text = "Download Speed: $spd\nGaming Ping: $avg & Jitter: $jit"
            }
        }.start()
    }
    @Suppress("DEPRECATION")
    private fun pingGw() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val gw = wm.dhcpInfo.gateway
        val ip = if (gw != 0) Formatter.formatIpAddress(gw) else return
        Thread {
            val t0 = System.currentTimeMillis()
            val ok = try { InetAddress.getByName(ip).isReachable(1000) } catch (_: Exception) { false }
            val ms = System.currentTimeMillis() - t0
            runOnUiThread {
                AlertDialog.Builder(this).setTitle("Gateway Ping").setMessage("IP: $ip\nStatus: ${if (ok) "Online ($ms ms)" else "Offline"}").setPositiveButton("Open Admin") { _, _ -> openGw() }.setNegativeButton("Close", null).show()
            }
        }.start()
    }

    private fun card(t: String, b: String, c: (LinearLayout.() -> Unit)? = null) {
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 28)
            background = GradientDrawable().apply {
                setColor(card)
                cornerRadius = 28f
            }
        }
        txtIn(l, t, 12, acc, true)
        if (b.isNotBlank()) txtIn(l, b, 14, wht, false)
        c?.invoke(l)
        root.addView(l, LinearLayout.LayoutParams(-1, -2))
    }

    private fun box(s: String) = TextView(this).apply {
        text = s
        textSize = 13.5f
        setTextColor(mut)
        setPadding(24, 20, 24, 20)
        background = GradientDrawable().apply {
            setColor(0xFF0E1624.toInt())
            cornerRadius = 18f
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = 12
            bottomMargin = 8
        }
    }

    private fun btn(p: LinearLayout, s: String, col: Int, a: () -> Unit) {
        p.addView(Button(this).apply {
            text = s
            setTextColor(wht)
            isAllCaps = false
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            background = GradientDrawable().apply {
                setColor(col)
                cornerRadius = 20f
            }
            setOnClickListener { a() }
        }, LinearLayout.LayoutParams(-1, -2).apply {
topMargin = 14 })
    }

    private fun txt(v: String, s: Int, c: Int, b: Boolean) = txtIn(root, v, s, c, b)

    private fun txtIn(p: LinearLayout, v: String, s: Int, c: Int, b: Boolean) {
        p.addView(TextView(this).apply {
            text = v
            textSize = s.toFloat()
            setTextColor(c)
            if (b) setTypeface(null, Typeface.BOLD)
            setPadding(0, 4, 0, 8)
        }, LinearLayout.LayoutParams(-1, -2))
    }

    private fun sp(px: Int) = root.addView(View(this), LinearLayout.LayoutParams(1, px))

    @Suppress("DEPRECATION","MissingPermission")
    private fun scanChan() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        if (!locOn()) {
            chanTxt.text = "Turn ON Phone Location first."
            return
        }
        try { wm.startScan() } catch (_: Exception) {}
        val res = try { wm.scanResults } catch (_: Exception) { emptyList() }
        if (res.isNullOrEmpty()) {
            chanTxt.text = "No nearby networks returned (wait 10s and retry)."
            return
        }
        val top = res.sortedByDescending { it.level }.take(8).map {
            val n = if (it.SSID.isNullOrBlank()) "[Hidden]" else it.SSID
            val ch = if (it.frequency in 2412..2472) (it.frequency - 2407) / 5 else if (it.frequency in 5170..5825) (it.frequency - 5000) / 5 else 0
            "$n - Ch $ch (${if (it.frequency in 4901..6000) "5G" else "2.4G"}) - ${it.level} dBm"
        }
        chanTxt.setTextColor(grn)
        chanTxt.text = "Nearby WiFi (${res.size}):\n- " + top.joinToString("\n- ")
    }

    @Suppress("DEPRECATION")
    private fun openGw() {
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val gw = wm.dhcpInfo.gateway
        val ip = if (gw != 0) Formatter.formatIpAddress(gw) else "192.168.1.1"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://$ip")))
        } catch (_: Exception) {}
    }
}
