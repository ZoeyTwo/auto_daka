package com.hepburn.autodaka.launch

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat

/** 失败时的兜底通知。 */
object Notifier {

  private const val CHANNEL = "autodaka_fallback"
  private const val ID_LAUNCH = 10
  private const val ID_UNLOCK = 11
  private const val ID_DAKA = 12

  fun postOpenManually(context: Context) {
    ensureChannel(context)
    val pending = PendingIntent.getActivity(
      context, 0, AttendanceLauncher.intent(context),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notification = NotificationCompat.Builder(context, CHANNEL)
      .setSmallIcon(android.R.drawable.ic_dialog_info)
      .setContentTitle("打卡没有自动打开")
      .setContentText("点这里立即打开 welink 打卡页")
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(pending)
      .build()
    context.getSystemService(NotificationManager::class.java).notify(ID_LAUNCH, notification)
  }

  fun postUnlockFailed(context: Context, reason: String) {
    ensureChannel(context)
    val content = PendingIntent.getActivity(
      context, 1,
      android.content.Intent(context, com.hepburn.autodaka.MainActivity::class.java),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notification = NotificationCompat.Builder(context, CHANNEL)
      .setSmallIcon(android.R.drawable.ic_dialog_alert)
      .setContentTitle("自动解锁失败")
      .setContentText(reason)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(content)
      .build()
    context.getSystemService(NotificationManager::class.java).notify(ID_UNLOCK, notification)
  }

  /** 打卡页已打开，但多次重试后仍未确认成功。 */
  fun postDakaNotConfirmed(context: Context, reason: String) {
    ensureChannel(context)
    val pending = PendingIntent.getActivity(
      context, 2, AttendanceLauncher.intent(context),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notification = NotificationCompat.Builder(context, CHANNEL)
      .setSmallIcon(android.R.drawable.ic_dialog_alert)
      .setContentTitle("打卡可能没有成功")
      .setContentText("$reason，点这里打开打卡页")
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setAutoCancel(true)
      .setContentIntent(pending)
      .build()
    context.getSystemService(NotificationManager::class.java).notify(ID_DAKA, notification)
  }

  private fun ensureChannel(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
      NotificationChannel(CHANNEL, "打卡提醒", NotificationManager.IMPORTANCE_HIGH)
    )
  }
}