# 用 Intent 直接启动打卡入口，而不是模拟点击桌面快捷方式

本应用在触发时通过一个固定 Intent 直接进入 welink 的打卡页：
`act=VIEW`, `cmp=com.huawei.works/huawei.w3.ui.welcome.W3SplashScreenActivity`,
`es target=103`, `ei src=202`, `es uri=ui://welink.attendance/mainActivity?from=shortcut`。
这来自设备上 `cmd shortcut get-shortcuts --user 0 com.huawei.works` 中 pinned 的 `Attendance` 快捷方式。实测：锁屏状态下用 adb 发出该 Intent，welink 已直接进入 `com.huawei.works/.attendance.ui.activity.MainActivity`，不需要先打开 welink 首页再导航。

**为什么不模拟点击桌面图标**：依赖小米桌面布局、图标位置、无障碍点击坐标，任何一次桌面改版或图标重排都会失效，且不可测。**为什么不走 deeplink `ui://welink.attendance/...`**：welink 没有为该 scheme 注册外部入口，只有快捷方式的 intent 带 extras 时才生效。

**后果**：这个 Intent 是 welink 的内部实现，welink 升级可能改变 `target`/`src`/`uri` 参数。应用必须把该 Intent 做成可配置项（设置页可编辑并"测试启动"），而不是硬编码在代码里。
