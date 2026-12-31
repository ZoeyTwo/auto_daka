package com.hepburn.autodaka.ui.help

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.hepburn.autodaka.ui.theme.GlassCard
import com.hepburn.autodaka.ui.theme.ImmersiveHeader
import com.hepburn.autodaka.ui.theme.ImmersivePage
import com.hepburn.autodaka.ui.theme.headerProgressForPx

private data class HelpSection(val title: String, val body: String)

private val sections = listOf(
  HelpSection(
    "它做什么",
    "在你设定的时间、位置、WiFi 条件下，自动解锁屏幕并打开 welink 的打卡入口。\n\n" +
      "它只负责“打开打卡页”，不判定打卡是否成功；是否在有效区域内打卡，由 welink 自己判断。",
  ),
  HelpSection(
    "首次使用：完成授权",
    "打开 App，首屏「状态」页会列出需要的权限，逐项点开完成：\n" +
      "1. 无障碍服务 —— 自动解锁的核心，用于识别并点击锁屏 PIN 键盘。\n" +
      "2. 悬浮窗权限 —— 允许后台启动界面。\n" +
      "3. 电池优化白名单 —— 防止后台服务被系统冻结。\n" +
      "4. 自启动 —— 小米安全中心 → 应用信息 → 自启动。\n" +
      "5. 后台弹出界面 = 始终允许 —— 小米安全中心 → 权限管理 → 其他权限。\n" +
      "6. 位置：精确位置 + 后台「始终允许」。\n" +
      "7. 通知 —— 前台服务与失败提醒。\n\n" +
      "不要开启「锁屏显示」权限：开启后解锁跳板会盖住 PIN 键盘，导致自动解锁失败。",
  ),
  HelpSection(
    "设置锁屏 PIN",
    "设置页 → 锁屏 PIN → 输入数字 PIN → 保存。\n\n" +
      "• PIN 用 Android Keystore 加密，只存在本机，不写入日志与导出文件。\n" +
      "• 未设置 PIN 时不会尝试解锁，只会发通知。\n" +
      "• 不会移除你的锁屏密码，也不修改系统设置。",
  ),
  HelpSection(
    "围栏（位置触发）",
    "围栏 → 右下角 + → 新增围栏。\n\n" +
      "• 圆形：点击地图选择中心点，拖动滑条调整半径。\n" +
      "• 多边形：点按地图添加顶点（至少 3 个），拖动橙色顶点可微调形状。\n" +
      "• 蓝色图钉是实时位置；右上角定位按钮「回到当前位置」会清除已选中心并回到真实位置。\n" +
      "• 可搜索地址快速定位；保存后可用列表里的开关临时停用。",
  ),
  HelpSection(
    "WiFi 触发",
    "WiFi → 先连上公司 WiFi → 点「添加当前 WiFi」。\n\n" +
      "对每个 SSID 可分别控制「连接时触发」「断开时触发」。Android 10 起应用读不到系统已保存的 WiFi 列表，" +
      "所以需要先连上再添加。",
  ),
  HelpSection(
    "时间窗口",
    "设置 → 时间窗口：可以创建多条规则，勾选的多条同时生效、取并集 —— 只要当前时间落在任意一条勾选的窗口里就允许触发。\n\n" +
      "每条规则由“起始星期 → 结束星期”加起止时间组成，星期区间可以跨周（例如周六至周一）。" +
      "一条都不勾选或没有窗口时，全天都可以触发。",
  ),
  HelpSection(
    "固定时间打卡",
    "设置 → 固定时间打卡：添加「时间 + 星期」组合，可以加多个。\n\n" +
      "时间一到，只要人在「围栏向外扩展的范围」内就直接打卡，不用站在围栏里面。范围在同一个卡片里的「围栏外扩展（米）」设置，默认 3000 米。" +
      "它不受时间窗口限制，也不受冷却、去重、打卡次数限制影响：不管时间窗口怎么设置，固定时间到了就打卡。\n\n" +
      "• 到点前 10 分钟会自动切换到高频、高精度定位，保证判断用的是当下的位置。\n" +
      "• 10 分钟内刚刚成功打卡过，就不再重复打一次（避免「到公司已经打过了，固定时间又打一次」）；记录里会写「未执行 · 10 分钟内已成功打卡」。\n" +
      "• 不在范围内不会打卡，记录里会写「未执行 · 不在打卡范围（围栏外扩 N 米）」。\n" +
      "• welink 自己还有真实的打卡有效范围：如果你不在它的范围内，打卡会失败（记录里显示「打卡失败」）；等你走进它的范围后，进出围栏或连上公司 WiFi 时会再自动打一次。",
  ),
  HelpSection(
    "固定时间打卡范围怎么看",
    "围栏页顶部有一张说明卡，写着当前外扩多少米以内会触发（只有启用了固定时间时才显示）。\n\n" +
      "编辑或新建围栏时，地图上那圈淡色范围（浅色边框 + 很淡的填充）就是「围栏 + 外扩」的范围，会随你改形状、改半径实时变化；"
      + "范围比较大，缩小地图就能看到完整一圈。它只是示意图：" +
      "多边形按质心向外推算出虚线，曲线的转角处会有少量误差。",
  ),
  HelpSection(
    "省电说明",
    "服务按你离公司围栏的距离自动调整定位频率，不在公司附近时不会一直高频定位：\n" +
      "• 围栏内：60 秒一次低功耗定位（离开判定靠 WiFi 断开兜底，最多晚约 90 秒触发「离开围栏」）。\n" +
      "• 离围栏 2–5 公里：30 秒一次低功耗定位。\n" +
      "• 离围栏 5 公里以外：60 秒一次低功耗定位，并关闭 WiFi 扫描。\n" +
      "• 离围栏 2 公里内：10 秒一次高精度定位，保证进出判定准确。\n" +
      "• 固定时间前 10 分钟：临时切到 10 秒高精度。\n" +
      "• 没有任何启用的围栏时，完全停止定位。\n\n" +
      "暂停（通知上的「暂停 1 小时」）会同时停止定位和 WiFi 监听。",
  ),
  HelpSection(
    "触发参数",
    "设置 → 触发参数：\n" +
      "• 防抖（默认 30 秒）：进入围栏、连上 WiFi、离开围栏、断开 WiFi 都需要持续这么久才触发，" +
      "避免在边界来回走动、反复断连时反复触发；期间条件恢复（又回到围栏/又连上）会取消。\n" +
      "• 冷却（默认 5 分钟）：同一个触发源触发后，冷却时间内不会再次触发。\n" +
      "• 去重（默认 30 秒）：任意触发源触发后，其它触发源在这段时间内不再重复打开，多个条件同时满足也只打开一次。单位可选秒或分钟。\n" +
      "• 打卡重试（默认 3 次）：打开打卡页后没打上时的自动重试次数（见下一节）。\n" +
      "• 打卡次数限制：添加「时间段 + 最多次数」规则（可加多条、单独启停），在规则的时间段内，" +
      "围栏与 WiFi 触发最多真实打开打卡页指定次数，超出的不打开，记录里会写" +
      "「未执行 · 打卡次数已达上限」。次数按天计算，过了当天零点重新计数。" +
      "适合上下楼导致 WiFi 反复断连、一天重复打卡太多次的场景；固定时间打卡不受次数限制。\n\n" +
      "「当前生效」一行显示已保存的实际值，「恢复默认」一键恢复为 30 秒 / 5 分钟 / 30 秒 / 3 次。" +
      "输入框里没保存的修改不会生效，重新进入设置页会恢复成当前生效值。",
  ),
  HelpSection(
    "打卡页自动补点",
    "打卡页打开后会自动盯着页面中央的状态：\n" +
      "• 绿色「点击打卡」：点它，开始打卡；\n" +
      "• 绿色「正在打卡」持续 2 秒没变化：认为卡住了，再点一次；\n" +
      "• 红色「重新打卡」：再点一次；\n" +
      "• 变成勾号（随后是时钟）：打卡完成。\n\n" +
      "重试次数用「打卡重试」设置；用尽仍失败会发一条「打卡可能没有成功」的通知。" +
      "如果 welink 已经不在前台（你切走了、手机被你接管），本次自动逻辑会直接放弃。",
  ),
  HelpSection(
    "触发后会发生什么",
    "1. 锁屏状态：点亮屏幕 → 透明跳板唤起 PIN 键盘 → 无障碍逐位输入 PIN → 校验已解锁。\n" +
      "   键盘没出现最多重试 5 次；PIN 输错会立即停止，避免连续错误锁机。\n" +
      "   如果在你输入 PIN 的过程中自己用指纹/人脸/密码解锁了，会立即停止输入并直接打开打卡页。\n" +
      "2. 打开 welink 打卡页（桌面「打卡」快捷方式的参数），然后自动补点打卡。\n" +
      "3. 失败时（解锁多次失败、未设置 PIN、拉起失败、打卡多次未成功）会发高优先级通知。\n" +
      "4. 每次触发、每次被拦下的原因（冷却/去重/不在窗口/防抖取消等）都会记入「记录」。",
  ),
  HelpSection(
    "测试一次",
    "设置 → 测试 → 按钮：完整走一遍 点亮屏幕 → 解锁 → 打开 welink 打卡页，用来确认整条链路可用。\n\n" +
      "• 「延迟（秒）」默认 10：点按钮后等这么久才执行，留出时间按电源键熄屏、锁屏，这样才会真正走解锁流程（0 表示立即执行，手机已解锁时会跳过解锁）。\n" +
      "• 记录里的来源显示为「手动测试」，不会影响防抖/冷却/时间窗口。",
  ),
  HelpSection(
    "记录与导出",
    "「记录」页保留最近 1000 条：时间、触发源、围栏/SSID 名称、解锁结果、是否拉起、失败原因。\n\n" +
      "支持导出 JSON / CSV 到本地。不记录 PIN，也不记录原始位置坐标。",
  ),
  HelpSection(
    "常见问题",
    "• 打卡页打不开：先在 设置 → 打卡入口 Intent 点「测试启动」。welink 升级后参数可能变化，可在这里修正。\n" +
      "• 重装 APK 后：无障碍服务会失效，MIUI「后台弹出界面」可能被重置，需要重新授权、复查。\n" +
      "• 手动点输入框时输入法弹不出来：一般是微信输入法的“收起态”，切换输入法或重启输入法即可，不影响自动触发流程。\n" +
      "• 想临时停用：围栏、WiFi 都有独立开关；时间窗口改为其它规则即可。\n" +
      "• 公司对自动化打卡的许可：由使用者自行确认。",
  ),
  HelpSection(
    "隐私",
    "所有数据只保存在本机：不上传，不接入统计或崩溃上报。",
  ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
  BackHandler(onBack = onBack)
  val scrollState = rememberScrollState()
  ImmersivePage(
    scrollProgress = { headerProgressForPx(scrollState.value) },
    header = { ImmersiveHeader(title = "使用说明", onBack = onBack) },
  ) { topInset ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(scrollState)
        // 首段是直接排的文字，不在卡片里；补上卡片内边距那么高的一段，和其他页面的第一行字对齐
        .padding(start = 16.dp, end = 16.dp, top = topInset + 16.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        "全勤不会接管你的手机，只在满足条件时把 welink 的打卡页打开。",
        style = MaterialTheme.typography.bodyMedium,
      )
      sections.forEach { section ->
        GlassCard(Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(section.title, style = MaterialTheme.typography.titleMedium)
            Text(section.body, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
      Text(
        "全勤 1.5.0 · 数据仅保存在本机",
        style = MaterialTheme.typography.bodySmall,
      )
    }
  }
}
