package com.hepburn.autodaka

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import com.hepburn.autodaka.map.AmapPrivacy
import com.hepburn.autodaka.service.AutodakaForegroundService
import com.hepburn.autodaka.ui.AppRoot

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    AmapPrivacy.init(this)

    ContextCompat.startForegroundService(
      this, Intent(this, AutodakaForegroundService::class.java)
    )

    enableEdgeToEdge()
    // 背景由 AppBackdrop 绘制，去掉系统给导航栏加的对比度遮罩，保持全透明
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
      window.isNavigationBarContrastEnforced = false
    }
    // 禁用系统自动填充，避免 MIUI 的「自动填充」浮层拦截文本框点击与输入法
    window.decorView.importantForAutofill =
      android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
    setContent {
      AppRoot()
    }
  }
}
