package com.example.gpsbridge
import android.app.*
import android.content.Context
import android.content.Intent
import android.location.*
import android.os.*
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket

/** UDP 4440 으로 들어오는 JSON 또는 NMEA($GPRMC/$GNRMC) 를 모의 위치(gps/network)로 주입 */
class MockGpsService : Service() {
  private lateinit var lm: LocationManager
  @Volatile private var running = false
  private var sock: DatagramSocket? = null
  private val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)

  override fun onBind(i: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    val nm = getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("gps", "GPS Bridge", NotificationManager.IMPORTANCE_LOW))
    startForeground(1, Notification.Builder(this, "gps").setContentTitle("GPS Bridge").setContentText("UDP 4440 수신 중")
      .setSmallIcon(android.R.drawable.ic_menu_mylocation).build())
    lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
    running = true
    Thread { loop() }.start()
  }

  private fun setupProviders(): Boolean = try {
    for (p in providers) {
      try { lm.removeTestProvider(p) } catch (_: Exception) {}
      lm.addTestProvider(p, false, false, false, false, true, true, true,
        android.location.provider.ProviderProperties.POWER_USAGE_LOW,
        android.location.provider.ProviderProperties.ACCURACY_FINE)
      lm.setTestProviderEnabled(p, true)
    }
    true
  } catch (e: SecurityException) { false }   // 모의 위치 앱으로 선택되지 않음

  private fun loop() {
    sock = DatagramSocket(4440)
    val buf = ByteArray(2048)
    var ok = setupProviders()
    while (running) {
      val pkt = DatagramPacket(buf, buf.size)
      try { sock!!.receive(pkt) } catch (_: Exception) { break }
      if (!ok) { ok = setupProviders(); if (!ok) continue }
      val txt = String(pkt.data, 0, pkt.length).trim()
      val v = try { if (txt.startsWith("{")) parseJson(txt) else parseNmea(txt) } catch (_: Exception) { null } ?: continue
      push(v)
    }
  }

  private class Fix(val lat: Double, val lon: Double, val alt: Double, val speed: Float, val bearing: Float, val acc: Float)

  private fun parseJson(s: String): Fix {
    val j = JSONObject(s)
    return Fix(j.getDouble("lat"), j.getDouble("lon"), j.optDouble("alt", 0.0),
      j.optDouble("speed", 0.0).toFloat(), j.optDouble("bearing", 0.0).toFloat(), j.optDouble("acc", 5.0).toFloat())
  }

  // $GPRMC,hhmmss,A,ddmm.mmmm,N,dddmm.mmmm,E,knots,course,...
  private fun parseNmea(s: String): Fix? {
    for (line in s.lines()) {
      val f = line.split(",")
      if (f.size > 8 && (f[0].endsWith("RMC")) && f[2] == "A") {
        fun deg(v: String, h: String, d: Int): Double {
          val x = v.substring(0, d).toDouble() + v.substring(d).toDouble() / 60.0
          return if (h == "S" || h == "W") -x else x
        }
        return Fix(deg(f[3], f[4], 2), deg(f[5], f[6], 3), 0.0,
          (f[7].toFloatOrNull() ?: 0f) * 0.514444f, f[8].toFloatOrNull() ?: 0f, 5f)
      }
    }
    return null
  }

  private fun push(v: Fix) {
    for (p in providers) {
      val l = Location(p).apply {
        latitude = v.lat; longitude = v.lon; altitude = v.alt
        speed = v.speed; bearing = v.bearing; accuracy = v.acc
        time = System.currentTimeMillis()
        elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
      }
      try { lm.setTestProviderLocation(p, l) } catch (_: Exception) {}
    }
  }

  override fun onDestroy() {
    running = false; sock?.close()
    for (p in providers) try { lm.removeTestProvider(p) } catch (_: Exception) {}
    super.onDestroy()
  }
}
