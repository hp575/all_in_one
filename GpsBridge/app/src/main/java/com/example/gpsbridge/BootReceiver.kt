package com.example.gpsbridge
import android.content.*
class BootReceiver : BroadcastReceiver() {
  override fun onReceive(c: Context, i: Intent) { c.startForegroundService(Intent(c, MockGpsService::class.java)) }
}
