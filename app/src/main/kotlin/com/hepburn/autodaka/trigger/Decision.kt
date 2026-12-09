package com.hepburn.autodaka.trigger

sealed interface Decision {
  /**
   * 真正触发。[waitedSeconds] 是条件成立到正式触发之间的秒数（防抖等待），
   * 固定时间与手动测试为 0。记录页用它写「等了多久才触发」。
   */
  data class Trigger(val source: TriggerSource, val waitedSeconds: Long = 0L) : Decision

  /** 未触发。[note] 补充是哪扇围栏 / 哪个 WiFi、还剩多少秒等具体参数。 */
  data class Skipped(
    val source: TriggerSource,
    val reason: SkipReason,
    val note: String = "",
  ) : Decision

  enum class SkipReason {
    DISABLED,
    OUTSIDE_WINDOW,
    DEBOUNCING,
    /** 防抖期未满时条件又恢复了（离开后回到围栏、断开后又连上）。 */
    CANCELLED,
    COOLDOWN,
    DEDUP,
    /** 频率限制：规定时间内只允许打指定次数的卡，超出的不再重复打开。 */
    RATE_LIMITED,
  }
}

/** 供记录页使用的中文原因。 */
fun Decision.SkipReason.label(): String = when (this) {
  Decision.SkipReason.DISABLED -> "触发源已关闭"
  Decision.SkipReason.OUTSIDE_WINDOW -> "不在时间窗口内"
  Decision.SkipReason.DEBOUNCING -> "防抖中"
  Decision.SkipReason.CANCELLED -> "防抖期内已恢复，取消触发"
  Decision.SkipReason.COOLDOWN -> "冷却期内"
  Decision.SkipReason.DEDUP -> "去重窗口内"
  Decision.SkipReason.RATE_LIMITED -> "打卡次数已达上限"
}

/** 原因 + 具体参数，例如「冷却期内：同一来源还剩 240 秒冷却」。 */
fun Decision.Skipped.describe(): String =
  if (note.isBlank()) reason.label() else "${reason.label()}：$note"
