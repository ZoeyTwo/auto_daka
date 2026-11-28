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
}