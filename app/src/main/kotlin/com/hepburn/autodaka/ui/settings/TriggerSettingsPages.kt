package com.hepburn.autodaka.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hepburn.autodaka.config.AppSettings
import com.hepburn.autodaka.service.AutodakaForegroundService
import com.hepburn.autodaka.trigger.FixedTime
import com.hepburn.autodaka.trigger.RateLimitRule
import java.time.DayOfWeek
import java.util.UUID

/** 触发参数：防抖、冷却、去重、打卡重试。 */
@Composable
internal fun TriggerParamsPage(onBack: () -> Unit) {
  val context = LocalContext.current
  var debounce by remember { mutableStateOf(AppSettings.debounceSeconds(context).toString()) }
  val initialCooldown = remember { AppSettings.cooldownSeconds(context) }
  var cooldownUnitIsMinutes by remember {
    mutableStateOf(initialCooldown % 60L == 0L && initialCooldown >= 60)
  }
  var cooldown by remember {
    mutableStateOf(
      (if (cooldownUnitIsMinutes) initialCooldown / 60 else initialCooldown).toString()
    )
  }
  var unitMenuOpen by remember { mutableStateOf(false) }
  val initialDedup = remember { AppSettings.dedupSeconds(context) }
  var dedupUnitIsMinutes by remember {
    mutableStateOf(initialDedup % 60L == 0L && initialDedup >= 60)
  }
  var dedup by remember {
    mutableStateOf(
      (if (dedupUnitIsMinutes) initialDedup / 60 else initialDedup).toString()
    )
  }
  var dedupUnitMenuOpen by remember { mutableStateOf(false) }
  var dakaRetry by remember { mutableStateOf(AppSettings.dakaRetryCount(context).toString()) }
  var rateLimits by remember { mutableStateOf(AppSettings.rateLimits(context)) }
  var showRateDialog by remember { mutableStateOf(false) }
  var editingRate by remember { mutableStateOf<RateLimitRule?>(null) }
  var paramsVersion by remember { mutableIntStateOf(0) }
  var message by remember { mutableStateOf<String?>(null) }

  fun reloadConfig() {
    ContextCompat.startForegroundService(
      context,
      Intent(context, AutodakaForegroundService::class.java)
        .setAction(AutodakaForegroundService.ACTION_RELOAD_CONFIG)
    )
  }

  fun persistRateLimits(list: List<RateLimitRule>) {
    rateLimits = list
    AppSettings.saveRateLimits(context, list)
    reloadConfig()
  }

  SettingsPageScaffold(title = "触发参数", onBack = onBack) {
    SettingsCard("防抖与间隔") {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = debounce,
          onValueChange = { debounce = it.filter { c -> c.isDigit() } },
          label = { Text("防抖（秒）") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
        )
        NumberWithUnitField(
          value = cooldown,
          onValueChange = { cooldown = it.filter { c -> c.isDigit() } },
          label = "冷却",
          unitIsMinutes = cooldownUnitIsMinutes,
          menuOpen = unitMenuOpen,
          onMenuOpenChange = { unitMenuOpen = it },
          onUnitChange = { minutes ->
            if (minutes != cooldownUnitIsMinutes) {
              val seconds = cooldown.toLongOrNull()
              if (minutes) {
                cooldown = if (seconds != null && seconds % 60L == 0L) {
                  (seconds / 60).toString()
                } else {
                  "5"
                }
              } else {
                cooldown = seconds?.times(60)?.toString() ?: "300"
              }
              cooldownUnitIsMinutes = minutes
            }
          },
          modifier = Modifier.weight(1f),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberWithUnitField(
          value = dedup,
          onValueChange = { dedup = it.filter { c -> c.isDigit() } },
          label = "去重",
          unitIsMinutes = dedupUnitIsMinutes,
          menuOpen = dedupUnitMenuOpen,
          onMenuOpenChange = { dedupUnitMenuOpen = it },
          onUnitChange = { minutes ->
            if (minutes != dedupUnitIsMinutes) {
              val seconds = dedup.toLongOrNull()
              if (minutes) {
                dedup = if (seconds != null && seconds % 60L == 0L) {
                  (seconds / 60).toString()
                } else {
                  "5"
                }
              } else {
                dedup = seconds?.times(60)?.toString() ?: "300"
              }
              dedupUnitIsMinutes = minutes
            }
          },
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = dakaRetry,
          onValueChange = { dakaRetry = it.filter { c -> c.isDigit() } },
          label = { Text("打卡重试") },
          suffix = { Text("次", style = MaterialTheme.typography.bodyMedium) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
        )
      }
      val effective = remember(paramsVersion) {
        val d = AppSettings.debounceSeconds(context)
        val c = AppSettings.cooldownSeconds(context)
        val dd = AppSettings.dedupSeconds(context)
        listOf(
          "$d",
          if (c >= 60 && c % 60L == 0L) "${c / 60} 分钟" else "$c 秒",
          if (dd >= 60 && dd % 60L == 0L) "${dd / 60} 分钟" else "$dd 秒",
          "${AppSettings.dakaRetryCount(context)}",
        )
      }
      Text(
        "当前生效：防抖 ${effective[0]} 秒 · 冷却 ${effective[1]} · 去重 ${effective[2]} · " +
          "打卡重试 ${effective[3]} 次",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
          shape = MaterialTheme.shapes.extraLarge,
          onClick = {
            val d = debounce.toLongOrNull()
            val c = cooldown.toLongOrNull()
            val dd = dedup.toLongOrNull()
            val r = dakaRetry.toIntOrNull()
            if (d == null || c == null || dd == null || r == null) {
              message = "请输入有效的数字"
            } else {
              AppSettings.saveTriggerParams(
                context,
                d,
                if (cooldownUnitIsMinutes) c * 60 else c,
                if (dedupUnitIsMinutes) dd * 60 else dd,
              )
              AppSettings.saveDakaRetryCount(context, r)
              paramsVersion++
              reloadConfig()
              message = "触发参数已保存并生效"
            }
          },
          modifier = Modifier.weight(1f),
        ) { Text("保存触发参数") }
        OutlinedButton(
          onClick = {
            AppSettings.resetTriggerParams(context)
            AppSettings.saveDakaRetryCount(context, AppSettings.DEFAULT_DAKA_RETRY)
            debounce = AppSettings.DEFAULT_DEBOUNCE_SECONDS.toString()
            cooldownUnitIsMinutes = true
            cooldown = (AppSettings.DEFAULT_COOLDOWN_SECONDS / 60).toString()
            dedupUnitIsMinutes = false
            dedup = AppSettings.DEFAULT_DEDUP_SECONDS.toString()
            dakaRetry = AppSettings.DEFAULT_DAKA_RETRY.toString()
            paramsVersion++
            reloadConfig()
            message = "已恢复默认：防抖 30 秒 · 冷却 5 分钟 · 去重 30 秒 · 打卡重试 3 次"
          },
          modifier = Modifier.weight(1f),
        ) { Text("恢复默认") }
      }
    }

    SettingsCard("打卡次数限制") {
      Text(
        "在设定的时间段内，围栏与 WiFi 触发（进出围栏、连上/断开 WiFi）最多真实打开打卡页指定次数，" +
          "超出的会记「打卡次数已达上限」。适合上下楼导致 WiFi 反复断连、打卡太频繁的场景。" +
          "可以添加多个时间段，互不影响。",
        style = MaterialTheme.typography.bodySmall,
      )
      if (rateLimits.isEmpty()) {
        Text(
          "未设置次数限制",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      rateLimits.forEach { rule ->
        Row(verticalAlignment = Alignment.CenterVertically) {
          androidx.compose.material3.Switch(
            checked = rule.enabled,
            onCheckedChange = { on ->
              persistRateLimits(rateLimits.map {
                if (it.id == rule.id) it.copy(enabled = on) else it
              })
            },
          )
          Spacer(Modifier.width(14.dp))
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(rule.timeText(), style = MaterialTheme.typography.titleMedium)
            Text(
              "最多 ${rule.maxCount} 次" + if (rule.enabled) "" else "（已停用）",
              style = MaterialTheme.typography.bodySmall,
            )
          }
          IconButton(onClick = {
            editingRate = rule
            showRateDialog = true
          }) {
            Icon(Icons.Filled.Edit, contentDescription = "编辑")
          }
          Spacer(Modifier.width(6.dp))
          IconButton(onClick = {
            persistRateLimits(rateLimits.filterNot { it.id == rule.id })
            message = "已删除 ${rule.timeText()} 的次数限制"
          }) {
            Icon(Icons.Filled.Delete, contentDescription = "删除")
          }
        }
      }
      Button(
        shape = MaterialTheme.shapes.extraLarge,
        onClick = {
          editingRate = null
          showRateDialog = true
        },
        modifier = Modifier.fillMaxWidth(),
      ) { Text("新增次数限制") }
    }

    SettingsCard("参数说明") {
      Text(
        "防抖：进入围栏、连上 WiFi、离开围栏、断开 WiFi 后，都需要持续这么多秒才触发，" +
          "避免在边界来回走动或反复断连时反复触发。",
        style = MaterialTheme.typography.bodySmall,
      )
      Text(
        "冷却：同一个触发源触发一次后，在冷却时间内不会再次触发。单位可选秒或分钟。",
        style = MaterialTheme.typography.bodySmall,
      )
      Text(
        "去重：任意一个触发源触发后，在去重时间内其它触发源即使满足条件也不会再打开一次打卡页。" +
          "例如走进围栏的同时手机连上公司 WiFi，只会打开一次。",
        style = MaterialTheme.typography.bodySmall,
      )
      Text(
        "打卡重试：打卡页打开后，如果没有打上、卡在「正在打卡」超过 2 秒或显示「重新打卡」，" +
          "会自动再点一次，最多重试这么多回；重试用尽仍失败会发通知。",
        style = MaterialTheme.typography.bodySmall,
      )
      Text(
        "限制打卡频率：在设定的时间段内，围栏与 WiFi 触发最多真实打开打卡页指定次数，" +
          "超出记「打卡次数已达上限」。",
        style = MaterialTheme.typography.bodySmall,
      )
    }

    message?.let {
      Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }

  if (showRateDialog) {
    RateLimitDialog(
      initial = editingRate,
      onDismiss = {
        showRateDialog = false
        editingRate = null
      },
      onSave = { rule ->
        val next = if (editingRate == null) rateLimits + rule
        else rateLimits.map { if (it.id == rule.id) rule else it }
        persistRateLimits(next)
        showRateDialog = false
        editingRate = null
        message = "已保存 ${rule.timeText()} 最多 ${rule.maxCount} 次"
      },
    )
  }
}

@Composable
private fun NumberWithUnitField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  unitIsMinutes: Boolean,
  menuOpen: Boolean,
  onMenuOpenChange: (Boolean) -> Unit,
  onUnitChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    suffix = {
      Text(
        if (unitIsMinutes) "分钟" else "秒",
        style = MaterialTheme.typography.bodyMedium,
      )
    },
    trailingIcon = {
      Box {
        IconButton(onClick = { onMenuOpenChange(true) }) {
          Icon(Icons.Filled.ArrowDropDown, contentDescription = "选择单位")
        }
        DropdownMenu(
          expanded = menuOpen,
          onDismissRequest = { onMenuOpenChange(false) },
        ) {
          DropdownMenuItem(
            text = { Text("秒") },
            onClick = {
              onMenuOpenChange(false)
              onUnitChange(false)
            },
          )
          DropdownMenuItem(
            text = { Text("分钟") },
            onClick = {
              onMenuOpenChange(false)
              onUnitChange(true)
            },
          )
        }
      }
    },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    modifier = modifier,
  )
}

/** 时间窗口 + 固定时间打卡 + 围栏外扩展。 */
@Composable
internal fun SchedulePage(onBack: () -> Unit) {
  val context = LocalContext.current
  var rules by remember { mutableStateOf(AppSettings.windows(context)) }
  var enabledWindowIds by remember { mutableStateOf(AppSettings.enabledWindowIds(context)) }
  var showDialog by remember { mutableStateOf(false) }
  var editingRule by remember { mutableStateOf<AppSettings.WindowRule?>(null) }
  var fixedTimes by remember { mutableStateOf(AppSettings.fixedTimes(context)) }
  var fixedExpand by remember {
    mutableStateOf(AppSettings.fixedTimeExpandMeters(context).toString())
  }
  var showFixedDialog by remember { mutableStateOf(false) }
  var editingFixed by remember { mutableStateOf<FixedTime?>(null) }
  var message by remember { mutableStateOf<String?>(null) }

  fun reloadConfig() {
    ContextCompat.startForegroundService(
      context,
      Intent(context, AutodakaForegroundService::class.java)
        .setAction(AutodakaForegroundService.ACTION_RELOAD_CONFIG)
    )
  }

  fun persistRules(list: List<AppSettings.WindowRule>, enabled: Set<String>) {
    rules = list
    enabledWindowIds = enabled.filter { id -> list.any { it.id == id } }.toSet()
    AppSettings.saveWindowRules(context, rules, enabledWindowIds)
    reloadConfig()
  }

  fun persistFixedTimes(list: List<FixedTime>) {
    fixedTimes = list
    AppSettings.saveFixedTimes(context, list)
    reloadConfig()
  }

  SettingsPageScaffold(title = "时间与固定打卡", onBack = onBack) {
    SettingsCard("时间窗口") {
      Text(
        "可以创建多个窗口，勾选的多条窗口同时生效、取并集：只要任一窗口包含当前时间就允许触发。" +
          "起始星期与结束星期可以跨周，例如周六至周一。一条都不勾选或没有窗口时，全天都可以触发。",
        style = MaterialTheme.typography.bodySmall,
      )
      if (rules.isEmpty()) {
        Text(
          "未设置时间窗口：全天生效",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else if (enabledWindowIds.isEmpty()) {
        Text(
          "未勾选任何窗口：全天生效",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      rules.forEach { rule ->
        val checked = rule.id in enabledWindowIds
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(
            checked = checked,
            onCheckedChange = { on ->
              val next = if (on) enabledWindowIds + rule.id else enabledWindowIds - rule.id
              persistRules(rules, next)
              message = if (on) "已启用 ${rule.label()}" else "已停用 ${rule.label()}"
            },
          )
          Column(Modifier.weight(1f)) {
            Text(rule.label(), style = MaterialTheme.typography.bodyMedium)
            Text(
              if (checked) "已启用" else "未启用",
              style = MaterialTheme.typography.bodySmall,
              color = if (checked) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = {
            editingRule = rule
            showDialog = true
          }) {
            Icon(Icons.Filled.Edit, contentDescription = "编辑")
          }
          IconButton(onClick = {
            persistRules(rules.filterNot { it.id == rule.id }, enabledWindowIds - rule.id)
            message = "已删除 ${rule.label()}"
          }) {
            Icon(Icons.Filled.Delete, contentDescription = "删除")
          }
        }
      }
      Button(
        shape = MaterialTheme.shapes.extraLarge,
        onClick = {
          editingRule = null
          showDialog = true
        },
        modifier = Modifier.fillMaxWidth(),
      ) { Text("新增时间窗口") }
    }

    SettingsCard("固定时间打卡") {
      Text(
        "时间一到、并且人在「围栏向外扩展的范围」内，就直接打卡，不要求站在围栏里面：" +
          "不受时间窗口限制，也不受冷却、去重、打卡次数限制影响。" +
          "可以添加多个「时间 + 星期」组合，互不影响。",
        style = MaterialTheme.typography.bodySmall,
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = fixedExpand,
          onValueChange = { fixedExpand = it.filter { c -> c.isDigit() }.take(5) },
          label = { Text("围栏外扩展（米）") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          supportingText = { Text("默认 3000。到点时只要在这个范围内就打卡。") },
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Button(
          shape = MaterialTheme.shapes.extraLarge,
          onClick = {
            val v = fixedExpand.toIntOrNull()
            if (v == null || v > 20_000) {
              message = "围栏外扩展必须是 0–20000 的整数"
            } else {
              AppSettings.saveFixedTimeExpandMeters(context, v)
              fixedExpand = v.toString()
              reloadConfig()
              message = "已保存：固定时间打卡范围为围栏外扩 $v 米"
            }
          },
        ) { Text("保存") }
      }
      Text(
        "当前生效：围栏外扩 ${AppSettings.fixedTimeExpandMeters(context)} 米",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
      )
      if (fixedTimes.isEmpty()) {
        Text(
          "未设置固定时间",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      fixedTimes.sortedBy { it.minuteOfDay }.forEach { ft ->
        Row(verticalAlignment = Alignment.CenterVertically) {
          androidx.compose.material3.Switch(
            checked = ft.enabled,
            onCheckedChange = { on ->
              persistFixedTimes(fixedTimes.map {
                if (it.id == ft.id) it.copy(enabled = on) else it
              })
            },
          )
          Spacer(Modifier.width(14.dp))
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(ft.timeText(), style = MaterialTheme.typography.titleMedium)
            Text(
              daysLabel(ft.days) + if (ft.enabled) "" else "（已停用）",
              style = MaterialTheme.typography.bodySmall,
            )
          }
          IconButton(onClick = {
            editingFixed = ft
            showFixedDialog = true
          }) {
            Icon(Icons.Filled.Edit, contentDescription = "编辑")
          }
          Spacer(Modifier.width(6.dp))
          IconButton(onClick = {
            persistFixedTimes(fixedTimes.filterNot { it.id == ft.id })
            message = "已删除固定时间 ${ft.timeText()}"
          }) {
            Icon(Icons.Filled.Delete, contentDescription = "删除")
          }
        }
      }
      Button(
        shape = MaterialTheme.shapes.extraLarge,
        onClick = {
          editingFixed = null
          showFixedDialog = true
        },
        modifier = Modifier.fillMaxWidth(),
      ) { Text("新增固定时间") }
    }

    message?.let {
      Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }

  if (showDialog) {
    WindowRuleDialog(
      initial = editingRule,
      onDismiss = {
        showDialog = false
        editingRule = null
      },
      onSave = { rule ->
        val next = if (editingRule == null) rules + rule
        else rules.map { if (it.id == rule.id) rule else it }
        val nextEnabled = if (editingRule == null) enabledWindowIds + rule.id else enabledWindowIds
        persistRules(next, nextEnabled)
        showDialog = false
        editingRule = null
        message = "时间窗口已保存"
      },
    )
  }

  if (showFixedDialog) {
    FixedTimeDialog(
      initial = editingFixed,
      onDismiss = {
        showFixedDialog = false
        editingFixed = null
      },
      onSave = { ft ->
        val next = if (editingFixed == null) fixedTimes + ft
        else fixedTimes.map { if (it.id == ft.id) ft else it }
        persistFixedTimes(next)
        showFixedDialog = false
        editingFixed = null
        message = "固定时间 ${ft.timeText()} 已保存"
      },
    )
  }
}

@Composable
private fun RateLimitDialog(
  initial: RateLimitRule?,
  onDismiss: () -> Unit,
  onSave: (RateLimitRule) -> Unit,
) {
  var startText by remember {
    mutableStateOf(AppSettings.minuteToHm(initial?.startMinute ?: 8 * 60))
  }
  var endText by remember {
    mutableStateOf(AppSettings.minuteToHm(initial?.endMinute ?: 20 * 60))
  }
  var countText by remember { mutableStateOf((initial?.maxCount ?: 2).toString()) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "新增次数限制" else "编辑次数限制") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = startText,
            onValueChange = { startText = it },
            label = { Text("开始 HH:mm") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = endText,
            onValueChange = { endText = it },
            label = { Text("结束 HH:mm") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = countText,
          onValueChange = { countText = it.filter { c -> c.isDigit() }.take(2) },
          label = { Text("时段内最多打卡次数") },
          suffix = { Text("次", style = MaterialTheme.typography.bodyMedium) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          "时段按天重复，跨零点也可以（例如 22:00–02:00）。",
          style = MaterialTheme.typography.bodySmall,
        )
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        val start = hmToMinute(startText)
        val end = hmToMinute(endText)
        val count = countText.toIntOrNull()
        when {
          start == null || end == null -> error = "时间格式应为 HH:mm"
          count == null || count < 1 -> error = "次数至少为 1"
          else -> onSave(
            RateLimitRule(
              id = initial?.id ?: UUID.randomUUID().toString(),
              startMinute = start,
              endMinute = end,
              maxCount = count,
              enabled = initial?.enabled ?: true,
            )
          )
        }
      }) { Text("保存") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}

@Composable
private fun FixedTimeDialog(
  initial: FixedTime?,
  onDismiss: () -> Unit,
  onSave: (FixedTime) -> Unit,
) {
  var timeText by remember { mutableStateOf(initial?.timeText() ?: "08:30") }
  var days by remember { mutableStateOf(initial?.days ?: DayOfWeek.values().toSet()) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "新增固定时间" else "编辑固定时间") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = timeText,
          onValueChange = { timeText = it },
          label = { Text("时间 HH:mm") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Text("星期", style = MaterialTheme.typography.bodySmall)
        DayOfWeek.values().toList().chunked(4).forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { day ->
              FilterChip(
                selected = day in days,
                onClick = { days = if (day in days) days - day else days + day },
                label = { Text(dayLabel(day).removePrefix("周")) },
              )
            }
          }
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        val minute = hmToMinute(timeText)
        when {
          minute == null -> error = "时间格式应为 HH:mm"
          days.isEmpty() -> error = "至少选择一天"
          else -> onSave(
            FixedTime(
              id = initial?.id ?: UUID.randomUUID().toString(),
              minuteOfDay = minute,
              days = days,
              enabled = initial?.enabled ?: true,
            )
          )
        }
      }) { Text("保存") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}

@Composable
private fun WindowRuleDialog(
  initial: AppSettings.WindowRule?,
  onDismiss: () -> Unit,
  onSave: (AppSettings.WindowRule) -> Unit,
) {
  var startDay by remember { mutableStateOf(initial?.startDay ?: DayOfWeek.MONDAY) }
  var endDay by remember { mutableStateOf(initial?.endDay ?: DayOfWeek.FRIDAY) }
  var startText by remember {
    mutableStateOf(AppSettings.minuteToHm(initial?.startMinute ?: 0))
  }
  var endText by remember {
    mutableStateOf(AppSettings.minuteToHm(initial?.endMinute ?: 24 * 60 - 1))
  }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (initial == null) "新增时间窗口" else "编辑时间窗口") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DaySelector("起始", startDay) { startDay = it }
        DaySelector("结束", endDay) { endDay = it }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          OutlinedTextField(
            value = startText,
            onValueChange = { startText = it },
            label = { Text("开始 HH:mm") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = endText,
            onValueChange = { endText = it },
            label = { Text("结束 HH:mm") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        error?.let {
          Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        val start = hmToMinute(startText)
        val end = hmToMinute(endText)
        if (start == null || end == null) {
          error = "时间格式应为 HH:mm"
        } else {
          onSave(
            AppSettings.WindowRule(
              id = initial?.id ?: UUID.randomUUID().toString(),
              startDay = startDay,
              endDay = endDay,
              startMinute = start,
              endMinute = end,
            )
          )
        }
      }) { Text("保存") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("取消") }
    },
  )
}

@Composable
private fun DaySelector(
  label: String,
  selected: DayOfWeek,
  onSelect: (DayOfWeek) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text("$label：", modifier = Modifier.width(64.dp), style = MaterialTheme.typography.bodyMedium)
    Box {
      OutlinedButton(onClick = { expanded = true }) { Text(dayLabel(selected)) }
      DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false },
      ) {
        DayOfWeek.values().forEach { day ->
          DropdownMenuItem(
            text = { Text(dayLabel(day)) },
            onClick = {
              expanded = false
              onSelect(day)
            },
          )
        }
      }
    }
  }
}

internal fun daysLabel(days: Set<DayOfWeek>): String =
  if (days.size == 7) "每天"
  else days.sortedBy { it.value }.joinToString("、") { dayLabel(it) }

private fun dayLabel(day: DayOfWeek): String = when (day) {
  DayOfWeek.MONDAY -> "周一"
  DayOfWeek.TUESDAY -> "周二"
  DayOfWeek.WEDNESDAY -> "周三"
  DayOfWeek.THURSDAY -> "周四"
  DayOfWeek.FRIDAY -> "周五"
  DayOfWeek.SATURDAY -> "周六"
  DayOfWeek.SUNDAY -> "周日"
}

private fun hmToMinute(text: String): Int? {
  val parts = text.trim().split(":")
  if (parts.size != 2) return null
  val h = parts[0].toIntOrNull() ?: return null
  val m = parts[1].toIntOrNull() ?: return null
  if (h !in 0..23 || m !in 0..59) return null
  return h * 60 + m
}
