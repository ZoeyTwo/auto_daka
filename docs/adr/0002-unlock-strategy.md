# 解锁策略：有密码设备用无障碍点击锁屏键盘（实测可行）

Android 没有第三方 API 可以输入锁屏 PIN 或绕过生物识别，因此应用改用无障碍服务直接“点击”锁屏上的数字键完成解锁。

**实测结论（2026-11-22，Xiaomi 2510DRK44C / Android 17 / HyperOS V816 / 已设置锁屏 PIN）**：

- 锁屏 PIN 界面在无障碍树中是可见的：根节点下存在 `com.android.keyguard.PasswordTextView`（content-desc = "PIN 码区域"）以及 content-desc 为 `0`–`9`、`clickable=true` 的数字键 ViewGroup。
- 对这些数字键执行 `AccessibilityNodeInfo.ACTION_CLICK`，四个数字输入后系统自动校验并解锁。日志证据：`[keys] found [0..9, PIN]` → `[click] 0=true` → `[verify] locked=false`。
- **唤出 PIN 键盘的可靠方式是系统 bouncer**：由透明跳板 Activity 调用 `KeyguardManager.requestDismissKeyguard()`，系统即弹出 PIN 键盘，无障碍服务随后点击数字。日志：`[trampoline] requestDismissKeyguard issued, locked=true` → `[keys] found ...` → `[trampoline] unlocked`。
- **两个必须遵守的实现细节（真机踩坑）**：
  1. 跳板由**无障碍服务**启动，不由前台服务启动；
  2. 跳板**不要调用 `setShowWhenLocked(true)`**，只调用 `setTurnScreenOn(true)` 并请求 dismiss。否则跳板会覆盖锁屏（`mKeyguardOccluded=true`），bouncer 被压在下层，无障碍与 uiautomator 都看不到数字键盘（表现为 `digits=0`）。
- **MIUI「锁屏显示」权限不要开启**：设为「始终允许」会让跳板显示在锁屏之上并遮挡 bouncer；保持默认/拒绝即可。
- 重试策略：超时（键盘未出现）最多重试 **5 次**，每次 10 秒；PIN 输入后仍未解锁（PIN 错误）则**立即停止**，避免连续失败导致设备锁定。
- 失败过的做法：`dispatchGesture` 上滑唤出键盘（锁屏上不生效，3 秒后焦点仍是 systemui）；点击“上滑解锁”文本节点（返回 false）；按 `EditText` 类名找输入框（锁屏是 `PasswordTextView`）；在锁屏转场动画期间扫描（树里还没有键盘）；仅扫描 `rootInActiveWindow`（跳板存在时取不到 bouncer，需遍历所有可交互窗口）。

**完整链路已验证（2026-11-22，锁屏状态，连续 3 次无人值守跑通）**：点亮屏幕 → 无障碍启动跳板 + `requestDismissKeyguard` → 无障碍读数字键 → 逐键 `ACTION_CLICK` → 解锁 → 后台拉起 welink → 打卡页在前台 → `launch verified`。


**被否决的方案**：全屏通知让用户点一下（用户已拿起手机，直接点桌面快捷方式即可，通知没有增量价值）；仅在已解锁时触发（等于回到原始痛点）；不设锁屏密码（破坏其它应用的安全要求，用户明确拒绝）。

**后果**：无障碍服务成为核心依赖。应用必须保存锁屏 PIN 才能替你点击数字，因此 PIN 必须使用 Android Keystore 加密存储、不进日志、不进导出文件、不可被外部读取；设置页提供“修改/清除 PIN”。若将来系统隐藏锁屏键盘的无障碍节点，功能会整体失效，因此实现中必须把“找不到数字键”作为可记录的失败状态，而不是静默成功。
