package com.hepburn.autodaka.launch

import android.content.Context
import android.content.Intent

/** welink 打卡入口的启动。参数来自实测的 pinned shortcut intent。 */
object AttendanceLauncher {

  const val WELINK_PACKAGE = "com.huawei.works"

  fun intent(context: Context): Intent {
    val t = com.hepburn.autodaka.config.AppSettings.launchTarget(context)
    return Intent(t.action).apply {
      setClassName(t.packageName, t.className)
      putExtra("target", t.target)
      putExtra("src", t.src)
      putExtra("uri", t.uri)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
  }

  fun launch(context: Context): Boolean = runCatching {
    context.startActivity(intent(context))
    true
  }.getOrElse { false }

  /**
   * welink 桌面快捷方式的完整参数（从真机 pinned shortcut 读取并验证过）。
   * 三者都是同一结构：VIEW → W3SplashScreenActivity + extras{target, src, uri}。
   * uri 是 welink 云端下发的轻应用路由，welink 升级可能变化，失败时提示用户手动打开。
   */
  data class WelinkEntry(val key: String, val title: String, val uri: String)

  val welinkEntries = listOf(
    WelinkEntry("attendance", "打卡", "ui://welink.attendance/mainActivity?from=shortcut"),
    WelinkEntry("night_snack", "夜宵", "h5://281545199184689/html/index.html"),
    WelinkEntry("vehicle", "加班打车", "h5://521610235717186/html/index.html"),
  )

  fun welinkEntryIntent(entry: WelinkEntry): Intent = Intent(Intent.ACTION_VIEW).apply {
    setClassName(WELINK_PACKAGE, "huawei.w3.ui.welcome.W3SplashScreenActivity")
    putExtra("target", 103)
    putExtra("src", 202)
    putExtra("uri", entry.uri)
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  }

  /** 打开 welink 的某个桌面级入口（打卡 / 夜宵扫码 / 国内车辆服务）。 */
  fun launchWelinkEntry(context: Context, entry: WelinkEntry): Boolean = runCatching {
    context.startActivity(welinkEntryIntent(entry))
    true
  }.getOrElse { false }
}