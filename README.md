<div align="center">
  <img src="docs/assets/icon.png" width="112" alt="全勤图标" />

# 全勤 · auto_daka

**在合适的时间与地点，自动打开 welink 的打卡入口。**

按公司 WiFi、地理围栏、固定时间自动唤醒手机、解锁屏幕并跳转打卡页。
数据只留在本机，不上传、不接入统计。

[![Android](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Release](https://img.shields.io/github/v/release/ZoeyTwo/auto_daka?label=release)](https://github.com/ZoeyTwo/auto_daka/releases)
[![GitHub stars](https://img.shields.io/github/stars/ZoeyTwo/auto_daka?style=social)](https://github.com/ZoeyTwo/auto_daka/stargazers)

</div>

---

## 它做什么

全勤是一款个人向的 Android 自动打卡助手：在满足触发条件时，它会点亮屏幕、自动解锁，并通过 welink 的「打卡」快捷方式直接进入打卡页。

它只负责**打开打卡入口**，不代替 welink 判定打卡是否成功；是否在有效区域内、是否打卡成功，仍由 welink 自己决定。它也不会移除锁屏密码、修改系统设置或模拟考勤数据。

## 功能

- **多触发源**
  - 地理围栏：圆形 / 多边形，进入、离开分别可触发
  - WiFi：指定 SSID 的「连接时 / 断开时」分别可触发
  - 固定时间：每天到点自动打卡，不需要站在围栏里
- **贴合真实通勤**
  - 时间窗口：支持多条「星期区间 + 起止时间」规则，可跨周
  - 固定时间打卡自带「围栏外扩展」范围（默认 3000 米）
  - 防抖、冷却、去重与打卡重试均可调
- **自动解锁**
  - 通过无障碍服务点击锁屏数字键盘完成 PIN 解锁
  - PIN 使用 Android Keystore 加密（AES-GCM），密钥不可导出
  - 未设置 PIN 时只发通知，绝不尝试猜测
- **打卡补点重试**
  - 打开打卡页后盯住打卡状态，卡住或未成功时自动补点
  - 重试次数可配置，用尽仍失败会发通知
- **完整触发记录**
  - SQLite 本地记录每一次触发的原因、参数、等待时长与每个阶段的结果
  - 支持 JSON / CSV 导出，方便排查「为什么这次没打上」
- **省电定位**
  - 根据与围栏的距离自动切换定位频率与精度，远离公司时关闭 WiFi 扫描
- **可定制界面**
  - 7 套界面风格（版式、圆角、按钮、导航各不相同）与自选强调色
  - 沉浸式标题栏与页面转场

## 截图

| 状态（无彩色账本） | 状态（数据终端） |
| --- | --- |
| <img src="docs/screenshots/status-light.webp" width="280" alt="状态页 · 无彩色账本风格" /> | <img src="docs/screenshots/status-dark.webp" width="280" alt="状态页 · 数据终端风格" /> |

同一个状态页，两套风格对比。其余 5 套可在「设置 → 外观」中切换。

| 外观 | 关于 |
| --- | --- |
| <img src="docs/screenshots/appearance.webp" width="280" alt="外观设置：7 套风格" /> | <img src="docs/screenshots/about.webp" width="280" alt="关于页：赞助入口" /> |

## 工作原理

```mermaid
flowchart LR
    W[WiFi 连接 / 断开] --> S
    G[围栏进入 / 离开] --> S
    T[固定时间到点] --> S

    S[TriggerScheduler<br/>时间窗口 · 防抖 · 冷却 · 去重] --> E[TriggerExecutor]

    E --> A[点亮屏幕]
    A --> U[无障碍 PIN 解锁]
    U --> L[Intent 打开 welink 打卡页]
    L --> V[4 秒后校验前台应用]
    V --> R[(触发记录 · SQLite)]
    E -.失败.-> N[通知提醒]
```

触发判定与执行是分离的：`TriggerScheduler` 只回答“现在该不该触发、等了多久”，`AutodakaForegroundService` 负责汇总 WiFi / 定位 / 定时事件，`TriggerExecutor` 负责点亮、解锁、拉起与校验。每一步都会写入触发记录。

## 使用

完整步骤见 [docs/USAGE.md](docs/USAGE.md)，App 内「设置 → 使用说明」是同一份说明。

首次使用需要在系统里完成这些授权：

1. **无障碍服务**：自动解锁的核心（仅用于点击锁屏数字键盘）
2. **悬浮窗权限**：Android 10+ 后台拉起界面的必要条件
3. **电池优化白名单**：防止后台服务被冻结
4. **自启动 / 后台弹出界面**：小米 HyperOS 需要「始终允许」
5. **位置**：精确位置 + 后台「始终允许」
6. **通知**：前台服务与失败提醒

> 不要开启 MIUI 的「锁屏显示」：它会盖住 PIN 键盘，导致自动解锁失败。

然后在「设置 → 锁屏 PIN」保存 PIN，在「围栏 / WiFi」页添加触发源，并按需配置「时间与固定打卡」。

## 下载

预编译 APK 见 [Releases](https://github.com/ZoeyTwo/auto_daka/releases)。

> 发布包**未内置高德 Key**（保护个人配额）：地图、围栏与依赖定位的固定时间打卡不可用；WiFi 触发、自动解锁与触发日志可以体验。完整功能请按下文自行构建。

## 构建

环境要求：

- JDK 17+（开发时使用 JDK 21）
- Android SDK Platform 37、Build Tools
- 高德开放平台 Key（地图 SDK + Web 服务）

在根目录 `local.properties` 中配置（该文件已被 `.gitignore` 排除）：

```properties
sdk.dir=/path/to/Android/sdk

# 高德地图 / 定位 SDK（Android 平台）
AMAP_KEY=your_amap_android_key
# 高德 Web 服务（地点搜索）
AMAP_WEB_KEY=your_amap_web_key
```

高德 Key 需要绑定包名 `com.hepburn.autodaka` 与签名 SHA1；debug 与 release 签名不同，需分别注册。

构建与单元测试：

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

APK 输出在 `app/build/outputs/apk/debug/app-debug.apk`，安装：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> 当前 release 构建沿用调试签名，方便覆盖安装保留数据；正式分发前请配置自己的签名与 `RELEASE_*` 属性。

## 项目结构

```text
app/src/main/kotlin/com/hepburn/autodaka/
├── trigger/     触发决策、配置与调度（纯 Kotlin，可单测）
├── wifi/        WiFi 连接 / 断开监听
├── geofence/    圆形与多边形围栏、进入离开判定
├── location/    高德定位、电量分级、一次性定位
├── map/         地图隐私合规与 Web 地点搜索
├── unlock/      点亮屏幕与 PIN 解锁
├── service/     前台服务与无障碍服务
├── launch/      打卡入口跳转与失败通知
├── log/         触发记录（SQLite）
├── security/    PIN 的 Keystore 加密存储
├── ui/          Compose 界面、主题与页面
├── config/      设置项
└── data/        本地数据仓库

docs/
├── adr/         架构决策记录
├── agents/      开发流程说明
└── USAGE.md     使用说明
```

## 隐私与安全

- **不联网上报**：没有统计、崩溃上报、账号或云端同步。
- **PIN 加密存储**：AES-GCM + Android Keystore，密钥不出安全硬件；PIN 不写日志、不进入导出文件。
- **数据只在本机**：围栏、WiFi、设置与触发记录都保存在应用私有目录。
- **高德 SDK**：仅在绘制地图、地点搜索与定位时请求高德服务；首次调用前会完成隐私合规初始化。
- **无障碍权限**：仅用于识别锁屏数字键盘、以及 welink 打卡页上的打卡状态并执行点击；不采集、不上传屏幕内容。

## 已知限制

- welink 的打卡快捷方式属于其内部实现，升级后 `target` / `src` / `uri` 参数可能变化，因此打卡入口在设置中可编辑并支持「测试启动」。
- HyperOS 的后台限制较严：重装或升级 APK 后，建议重新确认「后台弹出界面」「自启动」「电池优化」仍为允许。
- 围栏判定依赖定位精度；高楼、地下车库等场景下触发可能延迟。
- 固定时间打卡的「围栏外扩展」范围是多边形按质心外推的近似示意，转角处有少量误差。

## 赞助

全勤免费开源，不接广告也不收集数据。如果它帮你省下了忘打卡的罚款，可以请作者喝杯咖啡。

| 支付宝 | 微信支付 |
| --- | --- |
| <img src="docs/assets/sponsor-alipay.jpg" width="280" alt="支付宝赞助码" /> | <img src="docs/assets/sponsor-wechat.png" width="280" alt="微信支付赞助码" /> |

## Star History

<a href="https://star-history.com/#ZoeyTwo/auto_daka&Date">
  <img src="https://api.star-history.com/svg?repos=ZoeyTwo/auto_daka&type=Date" alt="Star History Chart" width="640" />
</a>

## License

[MIT](LICENSE) © 2026 ZoeyTwo

图标素材与第三方许可见 [docs/ICON_LICENSE.md](docs/ICON_LICENSE.md)。地图与定位由[高德开放平台](https://lbs.amap.com/)提供。