package com.hepburn.autodaka.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hepburn.autodaka.R
import com.hepburn.autodaka.config.AppSettings
import com.hepburn.autodaka.security.PinStore
import com.hepburn.autodaka.service.AutodakaForegroundService
import com.hepburn.autodaka.ui.theme.GlassCard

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
          shape = MaterialTheme.shapes.extraLarge,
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
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
          shape = MaterialTheme.shapes.extraLarge,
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
        shape = MaterialTheme.shapes.extraLarge,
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
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
          shape = MaterialTheme.shapes.extraLarge,
          enabled = testDelay.toIntOrNull()?.let { it <= 300 } == true,
          onClick = {
            val delay = testDelay.toIntOrNull() ?: return@Button
            AppSettings.saveTestDelaySeconds(context, delay)
            message = "延迟已保存：$delay 秒"
          },
          modifier = Modifier.weight(1f),
        ) { Text("保存") }
        OutlinedButton(
          onClick = {
            AppSettings.saveTestDelaySeconds(context, AppSettings.DEFAULT_TEST_DELAY)
            testDelay = AppSettings.DEFAULT_TEST_DELAY.toString()
            message = "已恢复默认延迟 ${AppSettings.DEFAULT_TEST_DELAY} 秒"
          },
          modifier = Modifier.weight(1f),
        ) { Text("恢复默认") }
      }
      Button(
        shape = MaterialTheme.shapes.extraLarge,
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
        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

private const val REPO_URL = "https://github.com/ZoeyTwo/auto_daka"
private const val RELEASES_URL = "$REPO_URL/releases"
private const val ISSUES_URL = "$REPO_URL/issues/new"
private const val ICON_LICENSE_URL = "$REPO_URL/blob/main/docs/ICON_LICENSE.md"

private fun openUrl(context: Context, url: String) {
  runCatching {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
  }.onFailure {
    Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
  }
}

private fun shareApp(context: Context) {
  val send = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_SUBJECT, "全勤 · 自动打卡助手")
    putExtra(
      Intent.EXTRA_TEXT,
      "全勤：在满足 WiFi / 围栏 / 固定时间条件时，自动打开 welink 的打卡入口。\n$REPO_URL",
    )
  }
  runCatching {
    context.startActivity(Intent.createChooser(send, "分享全勤"))
  }.onFailure {
    Toast.makeText(context, "没有可用的分享应用", Toast.LENGTH_SHORT).show()
  }
}

private val changelog = listOf(
  "界面全新改版：7 套风格，版式、圆角、按钮与底部导航各不相同，不再只是换配色",
  "强调色可单独选择，同一套风格可以搭配不同颜色",
  "各页面标题与内容的间距统一",
  "新增「赞助」：关于页可查看支付宝与微信赞助码",
)

/** 关于：版本、更新内容、GitHub、分享与开源许可。 */
@Composable
internal fun AboutPage(onBack: () -> Unit, onOpenHelp: () -> Unit) {
  val context = LocalContext.current
  val version = remember(context) {
    runCatching {
      val info = context.packageManager.getPackageInfo(context.packageName, 0)
      "版本 ${info.versionName} · Build ${info.longVersionCode}"
    }.getOrDefault("版本 1.5.0")
  }
  // 正在查看的赞助码（drawable id），null 表示没打开
  var sponsor by remember { mutableStateOf<Int?>(null) }

  SettingsPageScaffold(title = "关于", onBack = onBack) {
    GlassCard(Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Box(
          modifier = Modifier
            .size(72.dp)
            .clip(MaterialTheme.shapes.medium)
            // 图标自带浅色底；深色模式下垫一块白色，免得白色线条融进深底
            .background(if (isSystemInDarkTheme()) Color(0xFFEDEAE3) else Color.Transparent),
        ) {
          Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = "全勤图标",
            modifier = Modifier.fillMaxSize(),
          )
        }
        Spacer(Modifier.height(12.dp))
        Text("全勤", style = MaterialTheme.typography.headlineSmall)
        Text(
          "AutoDaka · 自动打卡助手",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Text(
          version,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Text(
          "在满足 WiFi、围栏或固定时间条件时，自动点亮并解锁屏幕，打开 welink 的打卡入口。",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(
          shape = MaterialTheme.shapes.extraLarge,
          onClick = { openUrl(context, REPO_URL) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("去 GitHub 点个 Star")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = { openUrl(context, RELEASES_URL) },
            modifier = Modifier.weight(1f),
          ) { Text("检查更新") }
          OutlinedButton(
            onClick = onOpenHelp,
            modifier = Modifier.weight(1f),
          ) { Text("使用说明") }
        }
      }
    }

    SettingsCard("更新内容") {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          "v1.5.0",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Text(
          "2026-12-31",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      changelog.forEach { line ->
        Text("• $line", style = MaterialTheme.typography.bodySmall)
      }
      TextButton(
        onClick = { openUrl(context, RELEASES_URL) },
        contentPadding = PaddingValues(0.dp),
      ) {
        Text("查看全部版本")
        Spacer(Modifier.width(4.dp))
        Icon(
          Icons.Filled.OpenInNew,
          contentDescription = null,
          modifier = Modifier.size(14.dp),
        )
      }
    }

    SettingsCard("链接") {
      AboutLink(
        icon = Icons.Filled.Code,
        title = "GitHub 仓库",
        subtitle = "ZoeyTwo/auto_daka",
        onClick = { openUrl(context, REPO_URL) },
      )
      AboutLink(
        icon = Icons.Filled.BugReport,
        title = "问题反馈",
        subtitle = "在 GitHub 提交 Issue",
        onClick = { openUrl(context, ISSUES_URL) },
      )
      AboutLink(
        icon = Icons.Filled.Share,
        title = "分享给朋友",
        subtitle = "把全勤推荐给需要的人",
        onClick = { shareApp(context) },
      )
      AboutLink(
        icon = Icons.Filled.Description,
        title = "开源许可",
        subtitle = "MIT · 图标与第三方许可",
        onClick = { openUrl(context, ICON_LICENSE_URL) },
      )
    }

    SettingsCard("赞助") {
      Text(
        "全勤免费开源，不接广告也不收集数据。如果它帮你省下了忘打卡的罚款，可以请作者喝杯咖啡。",
        style = MaterialTheme.typography.bodySmall,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
          onClick = { sponsor = R.drawable.sponsor_alipay },
          modifier = Modifier.weight(1f),
        ) { Text("支付宝") }
        OutlinedButton(
          onClick = { sponsor = R.drawable.sponsor_wechat },
          modifier = Modifier.weight(1f),
        ) { Text("微信") }
      }
    }

    SettingsCard("隐私") {
      Text(
        "所有数据只保存在本机：不上传，不接入统计或崩溃上报。\n" +
          "锁屏 PIN 使用 Android Keystore 加密，不写入日志与导出文件。",
        style = MaterialTheme.typography.bodySmall,
      )
    }

    Text(
      "© 2026 ZoeyTwo · 数据仅保存在本机",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.fillMaxWidth(),
    )
  }

  // 赞助码放大显示，方便另一台设备扫码
  sponsor?.let { res ->
    AlertDialog(
      onDismissRequest = { sponsor = null },
      confirmButton = {
        TextButton(onClick = { sponsor = null }) { Text("关闭") }
      },
      text = {
        Image(
          painter = painterResource(res),
          contentDescription = "赞助码",
          modifier = Modifier.fillMaxWidth(),
          contentScale = ContentScale.FillWidth,
        )
      },
    )
  }
}

@Composable
private fun AboutLink(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Icon(
      Icons.Filled.ChevronRight,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(18.dp),
    )
  }
}
