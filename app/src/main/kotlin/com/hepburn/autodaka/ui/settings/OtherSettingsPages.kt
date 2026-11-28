package com.hepburn.autodaka.ui.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hepburn.autodaka.config.AppSettings
import com.hepburn.autodaka.security.PinStore
import com.hepburn.autodaka.service.AutodakaForegroundService

/** 锁屏 PIN：只在本机 Keystore 加密保存，不写日志。 */
@Composable
internal fun SecurityPage(onBack: () -> Unit) {
  val context = LocalContext.current
  var pin by remember { mutableStateOf("") }
  var hasPin by remember { mutableStateOf(PinStore.hasPin(context)) }
  var message by remember { mutableStateOf<String?>(null) }

  SettingsPageScaffold(title = "锁屏 PIN", onBack = onBack) {
    SettingsCard("锁屏 PIN") {
      Text(
        if (hasPin) "已设置（Android Keystore 加密，不写入日志与导出文件）"
        else "未设置，自动解锁不可用",
        style = MaterialTheme.typography.bodySmall,
      )
      OutlinedTextField(
        value = pin,
        onValueChange = { pin = it.filter { c -> c.isDigit() } },
        label = { Text("PIN") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
          enabled = pin.isNotBlank(),
          onClick = {
            PinStore.save(context, pin)
            hasPin = true
            pin = ""
            message = "PIN 已保存"
          },
          modifier = Modifier.weight(1f),
        ) { Text("保存") }
        OutlinedButton(
          enabled = hasPin,
          onClick = {
            PinStore.clear(context)
            hasPin = false
            message = "PIN 已清除"
          },
          modifier = Modifier.weight(1f),
        ) { Text("清除") }
      }
      message?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
      }
      Text(
        "触发时如果屏幕已锁定，会自动输入这里的 PIN 解锁后打开 welink。PIN 只存在本机，" +
          "不会出现在日志、导出文件或任何网络请求里。",
        style = MaterialTheme.typography.bodySmall,
      )
    }
  }
}

/** 打卡入口 Intent：welink 升级导致打开失败时手动修正。 */
@Composable
internal fun LaunchIntentPage(onBack: () -> Unit) {
  val context = LocalContext.current
  val savedTarget = remember { AppSettings.launchTarget(context) }
  var action by remember { mutableStateOf(savedTarget.action) }
  var pkg by remember { mutableStateOf(savedTarget.packageName) }
  var cls by remember { mutableStateOf(savedTarget.className) }
  var target by remember { mutableStateOf(savedTarget.target.toString()) }
  var src by remember { mutableStateOf(savedTarget.src.toString()) }
  var uri by remember { mutableStateOf(savedTarget.uri) }
  var message by remember { mutableStateOf<String?>(null) }

  SettingsPageScaffold(title = "打卡入口", onBack = onBack) {
    SettingsCard("打卡入口 Intent") {
      Text(
        "welink 升级导致打开失败时，可在这里修正参数。",
        style = MaterialTheme.typography.bodySmall,
      )
      OutlinedTextField(
        value = action, onValueChange = { action = it },
        label = { Text("action") }, singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = pkg, onValueChange = { pkg = it },
        label = { Text("包名") }, singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = cls, onValueChange = { cls = it },
        label = { Text("Activity") }, singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = target, onValueChange = { target = it.filter { c -> c.isDigit() } },
          label = { Text("target") }, singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = src, onValueChange = { src = it.filter { c -> c.isDigit() } },
          label = { Text("src") }, singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
        )
      }
      OutlinedTextField(
        value = uri, onValueChange = { uri = it },
        label = { Text("uri") }, singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
          onClick = {
            val t = target.toIntOrNull()
            val s = src.toIntOrNull()
            if (t == null || s == null) {
              message = "target/src 必须是数字"
            } else {
              AppSettings.saveLaunchTarget(
                context,
                AppSettings.LaunchTarget(action.trim(), pkg.trim(), cls.trim(), t, s, uri.trim()),
              )
              message = "打卡入口已保存"
            }
          },
          modifier = Modifier.weight(1f),
        ) { Text("保存") }
        OutlinedButton(
          onClick = {
            AppSettings.resetLaunchTarget(context)
            val d = AppSettings.launchTarget(context)
            action = d.action; pkg = d.packageName; cls = d.className
            target = d.target.toString(); src = d.src.toString(); uri = d.uri
            message = "已恢复默认"
          },
          modifier = Modifier.weight(1f),
        ) { Text("恢复默认") }
      }
      Button(
        onClick = {
          val t = target.toIntOrNull()
          val s = src.toIntOrNull()
          if (t == null || s == null) {
            message = "target/src 必须是数字"
          } else {
            val launch = Intent(action.trim()).apply {
              setClassName(pkg.trim(), cls.trim())
              putExtra("target", t)
              putExtra("src", s)
              putExtra("uri", uri.trim())
              addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            message = runCatching {
              context.startActivity(launch)
              "已发送测试启动"
            }.getOrElse { "启动失败：${it.message}" }
          }
        },
        modifier = Modifier.fillMaxWidth(),
      ) { Text("测试启动") }
      message?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
      }
    }

    SettingsCard("参数说明") {
      Text(
        "action：Intent 动作，通常保持 android.intent.action.VIEW。\n" +
          "包名 / Activity：welink 的包名与启动页。\n" +
          "target / src：桌面「打卡」快捷方式的内部来源参数。\n" +
          "uri：打卡页的 deep link，来自桌面快捷方式。",
        style = MaterialTheme.typography.bodySmall,
      )
    }
  }
}

/** 测试：完整走一次点亮 → 解锁 → 打卡。 */
@Composable
internal fun TestPage(onBack: () -> Unit) {
  val context = LocalContext.current
  var testDelay by remember { mutableStateOf(AppSettings.testDelaySeconds(context).toString()) }
  var message by remember { mutableStateOf<String?>(null) }

  SettingsPageScaffold(title = "测试", onBack = onBack) {
    SettingsCard("手动测试一次") {
      Text(
        "走一次完整流程：点亮屏幕 → 解锁 → 打开 welink 打卡页。",
        style = MaterialTheme.typography.bodySmall,
      )
      OutlinedTextField(
        value = testDelay,
        onValueChange = { testDelay = it.filter { c -> c.isDigit() }.take(3) },
        label = { Text("延迟（秒）") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        supportingText = {
          Text("点按钮后等这么多秒才执行，方便你先按电源键熄屏、锁屏，验证解锁流程。0 表示立即执行。")
        },
        modifier = Modifier.fillMaxWidth(),
      )
      Button(
        onClick = {
          val delay = testDelay.toIntOrNull()
          if (delay == null || delay > 300) {
            message = "延迟必须是 0–300 的整数"
          } else {
            AppSettings.saveTestDelaySeconds(context, delay)
            ContextCompat.startForegroundService(
              context,
              Intent(context, AutodakaForegroundService::class.java)
                .setAction(AutodakaForegroundService.ACTION_TEST_TRIGGER)
            )
            message = if (delay == 0) "已发送测试触发"
            else "已发送测试触发，$delay 秒后执行（现在可以熄屏）"
          }
        },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          if ((testDelay.toIntOrNull() ?: 0) > 0) "${testDelay.toInt()} 秒后测试一次"
          else "立即测试一次"
        )
      }
      message?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
      }
    }
  }
}

/** 帮助与关于：版本、隐私、使用说明入口。 */
@Composable
internal fun AboutPage(onBack: () -> Unit, onOpenHelp: () -> Unit) {
  SettingsPageScaffold(title = "帮助与关于", onBack = onBack) {
    SettingsCard("全勤") {
      Text("版本 1.3.0", style = MaterialTheme.typography.bodyMedium)
      Text(
        "在满足时间、位置、WiFi 条件时，自动点亮并解锁屏幕、打开 welink 的打卡入口。" +
          "只负责打开打卡页，是否打卡成功由 welink 自己判断。",
        style = MaterialTheme.typography.bodySmall,
      )
      Button(onClick = onOpenHelp, modifier = Modifier.fillMaxWidth()) {
        Text("打开使用说明")
      }
    }
    SettingsCard("隐私") {
      Text(
        "所有数据只保存在本机：不上传，不接入统计或崩溃上报。\n" +
          "锁屏 PIN 使用 Android Keystore 加密，不写入日志与导出文件。",
        style = MaterialTheme.typography.bodySmall,
      )
    }
  }
}
