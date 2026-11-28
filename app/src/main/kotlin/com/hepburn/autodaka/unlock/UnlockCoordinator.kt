package com.hepburn.autodaka.unlock

/**
 * 触发执行器与无障碍服务之间的进程内协调器。
 * 同一进程内运行，无需 IPC。
 */
object UnlockCoordinator {

  @Volatile
  private var pin: String? = null

  @Volatile
  private var callback: ((Boolean) -> Unit)? = null

  fun begin(pin: String, onResult: (Boolean) -> Unit) {
    this.pin = pin
    this.callback = onResult
  }

  fun isArmed(): Boolean = pin != null

  fun pinOrNull(): String? = pin

  fun finish(success: Boolean) {
    val cb = callback
    pin = null
    callback = null
    cb?.invoke(success)
  }

  fun cancel() {
    pin = null
    callback = null
  }
}