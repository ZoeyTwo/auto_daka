package com.hepburn.autodaka.trigger

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.app.KeyguardManager
import com.hepburn.autodaka.launch.AttendanceLauncher
import com.hepburn.autodaka.launch.Notifier
import com.hepburn.autodaka.security.PinStore
import com.hepburn.autodaka.service.AutodakaAccessibilityService
import com.hepburn.autodaka.unlock.UnlockCoordinator
import com.hepburn.autodaka.unlock.UnlockTrampolineActivity

/**
 * 执行一次触发：点亮屏幕 → （锁屏时）解锁 → 打开 welink 打卡页 → 校验。
 * 失败路径一律发兜底通知，不静默。
 */
class TriggerExecutor(private val context: Context) {

  private val handler = Handler(Looper.getMainLooper())
  private val keyguard by lazy { context.getSystemService(KeyguardManager::class.java) }
  private val logs by lazy { com.hepburn.autodaka.log.TriggerLogStore(context) }

  @Volatile
  private var running = false

  private var wakeLock: PowerManager.WakeLock? = null
  private var currentSource: TriggerSource? = null

  private fun log(stage: String, result: String, detail: String = "") {
    currentSource?.let { logs.add(it.name, stage, result, detail) }
  }

  fun execute(source: TriggerSource, detail: String = "") {
    if (running) {
      Log.i(TAG, "skip: executor busy, source=$source")
      logs.add(source.name, "触发", "未执行", listOf(detail, "上一次执行尚未结束").filter { it.isNotBlank() }.joinToString(" · "))
      return
    }
    running = true
    currentSource = source
    Log.i(TAG, "execute source=$source")
    logs.add(
      source.name, "触发", "开始",
      listOf(detail, "点亮屏幕，等待 0.7 秒让界面就绪")
        .filter { it.isNotBlank() }.joinToString(" · "),
    )
    wakeScreen()
    handler.postDelayed({ decide(source) }, 700)
  }

  private fun decide(source: TriggerSource) {
    if (!keyguard.isKeyguardLocked) {
      log("解锁", "跳过", "设备已解锁")
      launch(source)
      return
    }
    val pin = PinStore.load(context)
    if (pin.isNullOrBlank()) {
      fail("未设置锁屏 PIN，无法自动解锁")
      return
    }
    attemptUnlock(source, pin, 1)
  }

  private fun attemptUnlock(source: TriggerSource, pin: String, attempt: Int) {
    if (attempt > MAX_ATTEMPTS) {
      fail("解锁失败，已重试 $MAX_ATTEMPTS 次")
      return
    }
    Log.i(TAG, "unlock attempt $attempt/$MAX_ATTEMPTS")
    log("解锁", "尝试 $attempt/$MAX_ATTEMPTS", "等待解锁结果，最多 10 秒")
    startTrampoline()
    UnlockCoordinator.begin(pin) { unlocked ->
      if (unlocked) {
        log("解锁", "成功", "第 $attempt 次尝试")
        launch(source)
      } else {
        log("解锁", "失败", "PIN 错误，停止重试")
        fail("PIN 错误，已停止重试")
      }
    }
    handler.postDelayed({
      if (UnlockCoordinator.isArmed()) {
        UnlockCoordinator.cancel()
        UnlockTrampolineActivity.finishCurrent()
        log("解锁", "超时", "第 $attempt 次尝试")
        handler.postDelayed({ attemptUnlock(source, pin, attempt + 1) }, 500)
      }
    }, ATTEMPT_TIMEOUT_MS)
  }

  private fun launch(source: TriggerSource) {
    val launchAt = System.currentTimeMillis()
    val sent = AttendanceLauncher.launch(context)
    if (!sent) {
      fallback("无法启动 welink")
      return
    }
    log("启动", "已发送", "正在打开 welink，4 秒后校验前台是否成功")
    // 页面一打开就开始盯打卡状态；watch 自己会在 welink 不在前台时放弃
    AutodakaAccessibilityService.instance?.beginDakaWatch(source.name)
    verifyLaunch(source, launchAt, attempt = 1)
  }

  /** 4 秒后校验前台是不是 welink；锁屏过渡期间可能仍是 systemui，多等两轮再判失败。 */
  private fun verifyLaunch(source: TriggerSource, launchAt: Long, attempt: Int) {
    handler.postDelayed({
      val pkg = AutodakaAccessibilityService.lastForegroundPackage
      val at = AutodakaAccessibilityService.lastWindowAt
      val targetPkg = com.hepburn.autodaka.config.AppSettings.launchTarget(context).packageName
      when {
        pkg == null -> {
          log("启动", "已发送", "无障碍未启用，无法校验")
          Log.i(TAG, "launch sent, verification unavailable")
          finish()
        }
        pkg == targetPkg && at >= launchAt -> {
          log("启动", "成功", "已进入 welink")
          Log.i(TAG, "launch verified, source=$source")
          finish()
        }
        // 解锁后本应用自己的页面可能被系统/最近任务顶回前台（从设置页发起测试时尤其常见），
        // 这不是“用户接管”，而是 welink 被我们自己的界面盖住了：再拉一次。
        pkg == context.packageName && attempt < VERIFY_ATTEMPTS -> {
          Log.i(TAG, "own app in front, relaunch welink")
          AttendanceLauncher.launch(context)
          verifyLaunch(source, launchAt, attempt + 1)
        }
        attempt < VERIFY_ATTEMPTS -> {
          Log.i(TAG, "launch verify retry $attempt, front=$pkg")
          verifyLaunch(source, launchAt, attempt + 1)
        }
        else -> {
          log("启动", "失败", "前台为 $pkg")
          Notifier.postOpenManually(context)
          finish()
        }
      }
    }, 4_000)
  }

  private fun fail(reason: String) {
    Log.w(TAG, "fail: $reason")
    log("结束", "失败", reason)
    Notifier.postUnlockFailed(context, reason)
    finish()
  }

  private fun fallback(reason: String) {
    Log.w(TAG, "fallback: $reason")
    log("结束", "降级", reason)
    Notifier.postOpenManually(context)
    finish()
  }

  private fun finish() {
    running = false
    currentSource = null
    runCatching { wakeLock?.takeIf { it.isHeld }?.release() }
    wakeLock = null
  }

  private fun wakeScreen() {
    try {
      val power = context.getSystemService(PowerManager::class.java)
      if (!power.isInteractive) {
        val lock = power.newWakeLock(
          PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
          "autodaka:trigger"
        )
        lock.acquire(20_000)
        wakeLock = lock
      }
    } catch (e: Exception) {
      Log.w(TAG, "wake failed", e)
    }
  }

  private fun startTrampoline() {
    val service = AutodakaAccessibilityService.instance
    if (service != null) {
      service.startUnlockTrampoline()
    } else {
      runCatching {
        context.startActivity(
          Intent(context, UnlockTrampolineActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
      }.onFailure { Log.w(TAG, "trampoline start failed", it) }
    }
  }

  private companion object {
    const val TAG = "AutodakaTrigger"
    const val MAX_ATTEMPTS = 5
    const val ATTEMPT_TIMEOUT_MS = 10_000L
    const val VERIFY_ATTEMPTS = 3
  }
}