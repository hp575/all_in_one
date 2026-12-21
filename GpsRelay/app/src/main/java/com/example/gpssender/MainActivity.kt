package com.example.gpssender
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.*

/** 올인원 IP 입력 -> 시작. nMirror 와 동시에 실행하면 됨 */
class MainActivity : Activity() {
  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 1)
    val sp = getSharedPreferences("c", MODE_PRIVATE)
    val ip = EditText(this).apply { hint = "올인원 IP (예: 192.168.43.1)"; setText(sp.getString("ip", "")) }
    val start = Button(this).apply { text = "시작" }
    val stop = Button(this).apply { text = "중지" }
    start.setOnClickListener {
      sp.edit().putString("ip", ip.text.toString().trim()).apply()
      startForegroundService(Intent(this, SenderService::class.java))
    }
    stop.setOnClickListener { stopService(Intent(this, SenderService::class.java)) }
    setContentView(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40,40,40,40)
      addView(ip); addView(start); addView(stop) })
  }
}
