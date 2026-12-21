package com.example.gpssender
import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.*
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.*

/**
 * nMirror 가 차량(순정 안드로이드오토)에서 받은 GPS/속도 프레임을 그대로 가로채 올인원으로 중계.
 * nMirror 내부 프로토콜(분석 결과): 127.0.0.1:9735 TCP,
 *   [short 길이][Location Parcel 바이트] 반복, 프레임마다 클라이언트가 [short 1][byte 'M'(77)] 응답.
 * 이 앱은 nMirror 와 같은 폰에서 실행되며 같은 9735 에 클라이언트로 접속한다.
 */
class SenderService : Service() {
  @Volatile private var run = true
  override fun onBind(i: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    getSystemService(NotificationManager::class.java)
      .createNotificationChannel(NotificationChannel("s", "GPS Relay", NotificationManager.IMPORTANCE_LOW))
    val n = Notification.Builder(this, "s").setContentTitle("GPS Relay").setContentText("차량 GPS 를 올인원으로 중계 중")
      .setSmallIcon(android.R.drawable.ic_menu_mylocation).build()
    if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) else startForeground(1, n)
    val ip = getSharedPreferences("c", MODE_PRIVATE).getString("ip", "") ?: ""
    Thread { loop(ip) }.start()
  }

  private fun loop(ip: String) {
    val udp = DatagramSocket()
    val dst = InetAddress.getByName(ip)
    while (run) {
      try {
        Socket("127.0.0.1", 9735).use { s ->
          val inp = DataInputStream(s.getInputStream()); val out = DataOutputStream(s.getOutputStream())
          while (run) {
            val len = inp.readShort().toInt()
            if (len < 0 || len > 10240) break
            val b = ByteArray(len); inp.readFully(b)
            out.writeShort(1); out.writeByte(77); out.flush()          // nMirror 와 동일한 ack
            val p = Parcel.obtain()
            val l = try { p.unmarshall(b, 0, b.size); p.setDataPosition(0); Location.CREATOR.createFromParcel(p) } finally { p.recycle() }
            val j = JSONObject().put("lat", l.latitude).put("lon", l.longitude).put("alt", l.altitude)
              .put("speed", l.speed.toDouble()).put("bearing", l.bearing.toDouble())
              .put("acc", if (l.hasAccuracy()) l.accuracy.toDouble() else 5.0).toString().toByteArray()
            udp.send(DatagramPacket(j, j.size, dst, 4440))
          }
        }
      } catch (_: Exception) {}
      try { Thread.sleep(1000) } catch (_: Exception) {}
    }
    udp.close()
  }

  override fun onDestroy() { run = false; super.onDestroy() }
}
