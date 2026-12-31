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
private lateinit var root: LinearLayout
private lateinit var speedTxt: TextView
private lateinit var scanTxt: TextView
private lateinit var chanTxt: TextView
private lateinit var wanTxt: TextView
private val bg = 0xFF0B111E.toInt()
private val card = 0xFF151F32.toInt()
private val btn = 0xFF22334D.toInt()
private val pri = 0xFF0284C7.toInt()
private val acc = 0xFF38BDF8.toInt()
private val grn = 0xFF22C55E.toInt()
private val wht = 0xFFF8FAFC.toInt()
private val mut = 0xFF94A3B8.toInt()
private val seenAt = ConcurrentHashMap(16)
private val names = ConcurrentHashMap(16)
private var autoMon = true
private val hdl = Handler(Looper.getMainLooper())
private val ticker = object : Runnable { override fun run() { if (autoMon) { scanLan(true); hdl.postDelayed(this, 20000) } } }
override fun onCreate(b: Bundle?) { super.onCreate(b); root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36,44,36,44); setBackgroundColor(bg) }; setContentView(ScrollView(this).apply { setBackgroundColor(bg); addView(root) }); reqPerms(); render(); hdl.post(ticker) }
override fun onDestroy() { super.onDestroy(); autoMon = false; hdl.removeCallbacks(ticker) }
override fun onResume() { super.onResume(); render() }
override fun onRequestPermissionsResult(c: Int, p: Array<out String>, g: IntArray) { super.onRequestPermissionsResult(c,p,g); render() }
private fun reqPerms() { val l = ArrayList<String>(); if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) l.add(Manifest.permission.ACCESS_FINE_LOCATION); if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) != PackageManager.PERMISSION_GRANTED) l.add(Manifest.permission.NEARBY_WIFI_DEVICES); if (l.isNotEmpty()) ActivityCompat.requestPermissions(this, l.toTypedArray(), 101) }
private fun locOn(): Boolean { val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager; return if (Build.VERSION.SDK_INT >= 28) lm.isLocationEnabled else lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }
private fun render() { root.removeAllViews(); txt("PRO NETWORK INTELLIGENCE",12,acc,true); txt("Universal WiFi Pro",28,wht,true); txt("Device Model Fingerprinting, Live Uptime + Speed Suite",13,mut,false); sp(20); card("CONNECTED DEVICES, MODELS + LIVE UPTIME", "Auto-detects device brand/model + tracks connection time without router login.") { scanTxt = box("Auto-scanning WiFi devices + models..."); addView(scanTxt); btn(this,"Deep Scan Models + Refresh Uptime",pri) { scanLan(false) }; btn(this,"Ping Router Gateway",btn) { pingGw() } }; sp(18); card("LIVE CONNECTION + WAN INFO", wifiInfo()) { wanTxt = box("Public IP + ISP: Tap button below"); addView(wanTxt); if (!locOn()) btn(this,"Turn ON Phone Location (For SSID)",pri) { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }; btn(this,"Fetch Public IP + ISP",btn) { fetchWan() }; btn(this,"Copy Full Device + WiFi Report",btn) { val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager; cm.setPrimaryClip(ClipData.newPlainText("WiFi", wifiInfo()+"\n\n"+scanTxt.text)); Toast.makeText(this@MainActivity,"Copied!",Toast.LENGTH_SHORT).show() } }; sp(18); card("SPEED + GAMING LATENCY TEST", "Measure real download speed + server ping (ms).") { speedTxt = box("Ready to test internet speed + ping."); addView(speedTxt); btn(this,"Run Speed + Gaming Ping Test",pri) { runSpeed() } }; sp(18); card("NEARBY WIFI + CHANNEL ANALYZER", "Inspect 2.4GHz / 5GHz channels + signal dBm.") { chanTxt = box("Tap below to scan nearby WiFi channels."); addView(chanTxt); btn(this,"Scan Nearby WiFi Channels",btn) { scanChan() } }; sp(18); card("ROUTER ADMIN + SYSTEM TOOLS", "Direct router login or Android WiFi settings.") { btn(this,"Open Router Admin Panel",pri) { openGw() }; btn(this,"Android WiFi Settings",btn) { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }; btn(this,"Refresh Dashboard",btn) { render() } } }
