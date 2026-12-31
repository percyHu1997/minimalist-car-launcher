# 极简车载桌面 · v2.7 全国离线版

适用于 **Android 10 及以上横屏车机**。待机时显示时钟、日期、蓝牙和 Wi-Fi 状态、中文航向罗盘与离线路网。轻触屏幕即可进入应用桌面。

**[下载正式签名 APK · 12.48 MB](https://github.com/percyHu1997/minimalist-car-launcher/releases/download/v2.7/MinimalistCarLauncher-v2.7-China.apk)**　·　[发布说明](https://github.com/percyHu1997/minimalist-car-launcher/releases/tag/v2.7)　·　[查看覆盖清单](app/src/main/assets/roads/catalog.tsv)　·　[源码 ZIP](https://github.com/percyHu1997/minimalist-car-launcher/archive/refs/tags/v2.7.zip)

![上海锁屏预览，演示定位点光晕的五秒呼吸周期](assets/shanghai-pulse-v27.png)

*上海路网效果预览。位置和速度为模拟输入。*

## 安装与操作

1. 停车后在车机上安装 APK。已安装同签名旧版的用户可以直接覆盖，保留桌面布局和已有定位缓存。
2. 按 Home 键，在系统提供的主屏幕应用选项中选择「极简车载桌面」。部分车机的默认桌面由厂商固定。
3. 授予使用期间的精确位置权限，首次使用时在能接收卫星信号的位置等待定位。长按罗盘可进入应用权限或定位设置。

| 操作 | 功能 |
| --- | --- |
| 轻触待机页 | 进入应用桌面 |
| 点击「添加」 | 选择要显示的应用 |
| 长按应用图标 | 置顶、调整顺序或移出桌面 |
| 点击锁屏图标，或在桌面 30 秒无操作 | 返回待机页 |

待机页用于显示信息，不提供设备安全锁功能。时钟读取 Android 系统时间。车机时间不准时，可在支持 GPS 校时的设备上打开系统校时选项。

## 全国离线地图

地图随 APK 安装，无需另下地图包。全国数据分为 **34 个省级分组、391 个地图区域**，每个区域有近景和全域两张图，共 **782 张**。离线地名索引包含 **3,207 个下级区域**。

- **位置和地名**　按 GPS 坐标匹配城市和区县，例如「上海市 · 黄浦区」和「杭州市 · 桐庐县」。正常行驶中连续三次定位确认后切换地名，跨区不重绘地图。
- **视野**　地图固定北向。城区近景通常横跨约 46 公里。到达近景边缘或在外围首次定位时切换至全域图，本次同城显示期间保持全域视野。
- **道路层级**　高速和快速路最醒目，主干道、省道和次干道逐级变暗。次干道优先保留较长的连续路段，按画面内总长度保留约一半，减少小屏幕上的细碎线条。
- **按需加载**　首次有效定位后读取索引，仅解码当前视图。后台线程合成静态底图，最多缓存三个区域的边界。刷新定位点时无需重绘整张地图。离开待机页后停止定位和动画。

路网经过筛选和简化，仅供背景显示，不能用于导航。部分地区的道路数据较少，行政区划和边界也可能与现状有差异。

## 如何判断定位状态

| 屏幕表现 | 含义 |
| --- | --- |
| 白色圆心，光晕静止 | 有有效位置，未触发高速呼吸或缺少速度数据 |
| 冰蓝光晕缓慢收放 | 达到 40 km/h 后每 5 秒呼吸一轮，低于 30 km/h 时恢复静态 |
| 光点变暗，位置固定 | 连续 8 秒未收到有效定位、GPS 已关闭或正在等待重新定位，显示最后一次有效位置 |
| 纯黑底，无地名和光点 | 可能尚无定位缓存、未授予精确位置权限或当前位置在覆盖范围外 |

**隐私**　应用不申请互联网访问权限，也不在后台持续定位。本机仅保存最后一组有效经纬度，新坐标覆盖旧值，不记录行驶轨迹。地库中重启后可从缓存恢复地图、地名和光点。撤销精确位置权限后不读取缓存。清除应用数据会同时删除缓存和桌面设置。

罗盘显示 GPS 测得的移动方向。低速或信号较差时，最近方向会变暗。静止时无法仅凭 GPS 判断车头朝向。

## 安装包与校验

| 项目 | 值 |
| --- | --- |
| 包名 | `com.minimalist.carlauncher` |
| 版本 | `2.7`（versionCode `9`） |
| APK 文件 | `MinimalistCarLauncher-v2.7-China.apk` |
| APK SHA-256 | `d9edf12be7e1bae987391c922f1f12c26c4cee4ddf00dd6a4009ffb56c29edfb` |
| 签名证书 SHA-256 | `cf3355ddad67e1069042b96f276daffdd181e357fd47bf7443b9d0d78604bb63` |

## 从源码构建

使用 JDK 17 或 21、Android SDK 33 和 Build Tools 34.0.0。仓库已包含制好的地图，构建应用无需重新抓取道路数据。

```sh
./gradlew assembleDebug
./gradlew lintRelease assembleRelease
```

调试包位于 `app/build/outputs/apk/debug/`。公开源码不包含发布私钥，本地构建的 Release APK 未签名。需要覆盖安装官方发布包时，请使用本仓库 Releases 中的同签名 APK。

### 离线测试

在项目根目录用 Kotlin 命令行工具执行以下命令，检查地图解码、跨区域切换、航向、呼吸周期和定位缓存。

```sh
src=app/src/main/java/com/minimalist/carlauncher
kotlinc "$src/roads/RoadData.kt" "$src/monitor/Course.kt" "$src/monitor/MotionPulse.kt" checks/*.kt -d checks.jar
kotlin -classpath checks.jar TestRoadsKt
kotlin -classpath checks.jar TestPulseKt
kotlin -classpath checks.jar TestCourseKt
kotlinc "$src/roads/RoadData.kt" "$src/monitor/Course.kt" "$src/monitor/MotionPulse.kt" "$src/monitor/GpsCourseMonitor.kt" checks/gps/*.kt -d gps.jar
kotlin -classpath gps.jar VerifyKt
```

这些测试使用本地数据和模拟定位事件。车机休眠唤醒、卫星接收效果和实际帧率仍需在目标设备上验证。

## 数据与设计资料

- 道路数据 © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)。[衍生路网数据库](app/src/main/assets/roads) 按照 [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/) 提供。
- 区域边界和名称来自 [DataV 地理小工具](https://datav.aliyun.com/portal/school/atlas/area_selector)、[taiwan-atlas](https://www.npmjs.com/package/taiwan-atlas) 及 OpenStreetMap。详见[数据来源与制图步骤](tools/roads/README.md)。
- [早期界面设计说明](SPEC.md) 记录 v2.0 的设计。项目与 Mercedes-Benz 无隶属关系，相关商标归各自权利人所有。
