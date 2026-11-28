package com.hepburn.autodaka.unlock

import android.app.Activity
import android.app.KeyguardManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager

/**
 * 透明跳板页：在锁屏上请求系统展示 PIN 键盘，随后由无障碍服务输入 PIN。
 */
class UnlockTrampolineActivity : Activity() {

  private val handler = Handler(Looper.getMainLooper())
  private val startedAt = System.currentTimeMillis()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    current = this
    window.addFlags(
      WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
    )
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
      // 不调用 setShowWhenLocked：跳板不覆盖锁屏，只负责请求系统弹出 bouncer。
      setTurnScreenOn(true)
    }
    requestDismiss()
    handler.post(poll)
  }

  override fun onNewIntent(intent: android.content.Intent) {
    super.onNewIntent(intent)
    requestDismiss()
  }

  private fun requestDismiss() {
    val keyguard = getSystemService(KeyguardManager::class.java)
    keyguard.requestDismissKeyguard(this, null)
    Log.i(TAG, "requestDismissKeyguard issued, locked=${keyguard.isKeyguardLocked}")
  }

  private val poll = object : Runnable {
    override fun run() {
      val keyguard = getSystemService(KeyguardManager::class.java)
      if (!keyguard.isKeyguardLocked) {
        Log.i(TAG, "unlocked, finishing trampoline")
        finish()
        return
      }
      if (System.currentTimeMillis() - startedAt > 25_000) {
        Log.w(TAG, "trampoline timeout")
        finish()
        return
      }
      handler.postDelayed(this, 500)
    }
  }

  override fun onDestroy() {
    if (current === this) current = null
    handler.removeCallbacksAndMessages(null)
    super.onDestroy()
  }

  companion object {
    private const val TAG = "AutodakaUnlock"

    @Volatile
    private var current: UnlockTrampolineActivity? = null

    fun finishCurrent() {
      current?.finish()
    }
  }
}