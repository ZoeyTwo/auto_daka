package com.hepburn.autodaka.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.hepburn.autodaka.service.AutodakaForegroundService

/** 仅 debug 构建存在：允许 adb 广播触发一次完整流程，用于真机验收。 */
class DebugTriggerReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    ContextCompat.startForegroundService(
      context,
      Intent(context, AutodakaForegroundService::class.java)
        .setAction(AutodakaForegroundService.ACTION_TEST_TRIGGER)
    )
  }
}