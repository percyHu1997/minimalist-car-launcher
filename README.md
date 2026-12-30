# 极简车载桌面 2.1 · 中文航向罗盘

Android 10 及以上，包名 `com.minimalist.carlauncher`，版本号 3。沿用 v2.0 的桌面数据和时钟。锁屏右侧车标与指针固定，中文八方位和刻度跟随行驶方向旋转。GPS 航向反映移动方向，倒车时与车头相反。

[下载 v2.1 正式版 APK](https://github.com/percyHu1997/minimalist-car-launcher/releases/download/v2.1/MinimalistCarLauncher-v2.1.apk) · [版本说明与校验值](https://github.com/percyHu1997/minimalist-car-launcher/releases/tag/v2.1)

![中文八方位罗盘设计稿，示例航向为东北](assets/compass-zh.png)

## 车机安装与使用

1. 停好车后打开正式版 APK，若车机已安装同签名 v2.0，选择更新。无需卸载原版。
2. 首次启动选择「仅在使用该应用时允许」并授权精确定位。拒绝不影响原有桌面。长按罗盘可以重新进入权限或定位设置。
3. 等待有效 GPS 定位。速度达到 5 km/h 且有可靠航向时，顶部三角指向行驶方向。定位未就绪时显示双横线。停车、低速或连续 8 秒无有效定位后，指针消失，最近方向以灰色保留。停稳时无法推断车头朝向。
4. 轻触进入桌面，退出锁屏或切到后台即停止 GPS 监听。没有后台定位，不记录轨迹，不要求联网。

## 构建

使用 JDK 17 或 21、Android SDK 33、Build Tools 34.0.0。执行 `./gradlew assembleDebug` 构建调试包。正式版由本机原工程签名，此源码包不含签名材料，`./gradlew assembleRelease` 生成未签名的包。自行签名的 APK 无法直接覆盖其他签名的版本。

航向逻辑可用 Kotlin 命令行单独测试。

```sh
kotlinc app/src/main/java/com/minimalist/carlauncher/monitor/Course.kt checks/TestCourse.kt -include-runtime -d checks.jar
java -jar checks.jar
```

## 测试与设计资料

手机演示使用模拟航向，已检查转向、跨越正北与低速显示。车机实测时请检查实际 GPS 数据、熄火唤醒和丢星恢复。正式版直接读取系统 GPS，不包含演示循环。

[原始 v2.0 规格](SPEC.md)与[六宫格设计稿](assets/launcher_ui.jpg)保留供参考。v2.1 新增前台定位权限，锁屏布局和权限说明以本页及工程源码为准。
