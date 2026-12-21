package com.example.gpsbridge
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView

class MainActivity : Activity() {
  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 1)
    startForegroundService(Intent(this, MockGpsService::class.java))
    setContentView(TextView(this).apply {
      textSize = 20f
      text = "GPS Bridge 실행 중 (UDP 4440)\n\n설정 > 개발자 옵션 > '모의 위치 앱 선택' 에서 GPS Bridge 를 선택하세요."
    })
    try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } catch (_: Exception) {}
  }
}
