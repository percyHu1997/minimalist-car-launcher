## project: Minimalist Car Launcher (极简车载桌面启动器)
version: "2.0"
target_soc: UNISOC SC9863A (8-core Cortex-A55 @ 1.6GHz)
board_codename: s9863a1h10 / s9863a1h10_Natv
abi: arm64-v8a
os: Android 10 (API 29, QP1A.190711.020)
sdk_config:
minSdk: 29
compileSdk: 33
targetSdk: 33
signing: release-keys (standard 3rd-party Launcher, no system signature, no root)
orientation: landscape (1024x600 / 1280x720)
apk_size_limit_mb: 5
architecture: Single-Activity + Dual-Layer Views (Zero Background Service)
ai_coding_ready: true

# 极简车载桌面启动器（Minimalist Car Launcher）需求确认单与详细设计文档（v2.0）

本文档采用结构化 Markdown 编写，专为人工评审确认及 AI 编程工具（Claude Code / Cursor / Codex）直接解析生成完整 Android Studio 工程而设计。

## 第一部分：需求确认单（Requirements Confirmation Sheet）

### 1.1 目标硬件与系统环境基线

| 规格项 | 确认参数 | 开发与适配约束 | 
| ----- | ----- | ----- | 
| 主控芯片（SoC） | 紫光展锐 UNISOC / SPRD SC9863A | 8 核 Cortex-A55 @ 1.6GHz，入门级性能，严控内存占用与过度绘制 | 
| 主板方案代号 | `s9863a1h10` / `s9863a1h10_Natv` | 展锐公版车机方案，禁止干扰原厂硬件及蓝牙服务 | 
| 指令集架构 | 64 位 `arm64-v8a` | 纯 Kotlin/Java 实现，无原生 `.so` 依赖 | 
| 操作系统 | Android 10（API 29，`QP1A.190711.020`） | `minSdk <= 29`，`compileSdk` / `targetSdk` 建议 29\~33 | 
| 系统签名 | 公版签名（`release-keys`） | 标准第三方 Launcher 权限，无需系统级签名、无需 Root | 
| 屏幕方向与分辨率 | 强制横屏（`landscape`），1024×600 / 1280×720 | 百分比/比例响应式布局，全屏沉浸式无系统栏 | 

### 1.2 核心需求清单（Confirmation Checklist）

| 需求 ID | 模块 | 需求规格摘要 | 确认状态 | 
| ----- | ----- | ----- | ----- | 
| `REQ-01` | 默认锁屏待机页 | 冷启动及 ACC 休眠唤醒默认展示；纯黑 `#000000` 全屏沉浸式左右分栏；左侧状态图标 + 24h 时钟 + 日期，右侧奔驰 Logo；轻触任意位置平滑进入桌面。 | \[ \] 已确认 | 
| `REQ-02` | 时钟防跳动与 Logo 定死 | 主时钟启用等宽数字（`tnum`）消除分钟跳变抖动；左右区域通过独立 50% `Guideline` 约束解耦，右侧奔驰 Logo 坐标绝对固定，绝不随左侧时间变化偏移。 | \[ \] 已确认 | 
| `REQ-03` | 应用启动器页（六宫格） | 深色极简全屏（`#000000` 或 `#121212`）；固定 2 行 × 3 列六宫格，充足留白适配行车盲操；超过 6 项时 `ViewPager2` 左右翻页并显示底部圆点指示器。 | \[ \] 已确认 | 
| `REQ-04` | 内置「一键锁屏」宫格 | 第一页固定保留 1 个「锁屏」功能格（默认第 1 格），不随应用列表变动；点击后立即切回默认锁屏待机页。 | \[ \] 已确认 | 
| `REQ-05` | 应用筛选、排序与长按编辑 | 自动扫描含 `Intent.CATEGORY_LAUNCHER` 的应用（排除自身）；支持长按宫格进行编辑（置顶、调整顺序、隐藏杂项应用），并支持恢复已隐藏应用，配置持久化至本地。 | \[ \] 已确认 | 
| `REQ-06` | 物理 Home 键分页行为 | 在六宫格第 2 页及以上按物理 Home 键时，平滑返回第 1 页；**按 Home 键不触发锁屏**（手动锁屏仅通过点击「锁屏」按钮触发）。 | \[ \] 已确认 | 
| `REQ-07` | 30 秒无操作自动锁屏 | 仅在启动器前台可见时计时；任意触摸/滑动（`dispatchTouchEvent`）重置计时；退入后台（`onPause`/`onStop`）立即清除计时；返回前台（`onResume`）重新计时。 | \[ \] 已确认 | 
| `REQ-08` | ACC 休眠唤醒与防弹回 | 监听 `ACTION_SCREEN_ON` 确保车机从 ACC 休眠唤醒时回到锁屏待机页；在 `onWindowFocusChanged(true)` 重刷沉浸式全屏，防止倒车影像/空调浮窗退出后状态栏残留。 | \[ \] 已确认 | 
| `REQ-09` | 蓝牙与 Wi-Fi 只读监听（含展锐兼容） | 仅申请 `ACCESS_WIFI_STATE`、`ACCESS_NETWORK_STATE`、`BLUETOOTH`；采用多源只读检测策略兼容展锐车机蓝牙栈；严禁调用蓝牙开关或扫描接口。 | \[ \] 已确认 | 
| `REQ-10` | 性能与体积红线 | 纯原生 Android XML + Kotlin，无重型第三方 UI 框架；APK < 5MB；单 Activity 零延迟切换；零常驻后台 Service；不申请定位、存储、无障碍等无关权限。 | \[ \] 已确认 | 

### 1.3 待确认配置项与签署

* **「锁屏」固定宫格位置**：\[ \] 第一页第 1 格（左上角，默认推荐） / \[ \] 第一页第 6 格（右下角）

* **锁屏页日期格式**：\[ \] `YYYY年MM月DD日`（默认推荐） / \[ \] `YYYY-MM-DD`

* **启动器页背景底色**：\[ \] 纯黑 `#000000` / \[ \] 极深灰 `#121212`（默认推荐，卡片边缘对比更清晰）

* **文档编号**：\_______\_ | **确认日期**：\_______\_ | **需求确认人**：\_______\_ | **开发负责人**：\_______\_

## 第二部分：详细技术设计文档（Detailed Design Specification）

### 2.1 总体架构与状态流转

采用 **单 Activity + 双视图层（Single-Activity Dual-Layer）** 架构，杜绝多 Activity 切换闪烁与后台 Service 内存开销。`MainActivity` 内部通过 `FrameLayout` 叠加底层 `LauncherView` 与顶层 `LockScreenView`，切换时使用 150ms Alpha 渐变动画并同步管理 30 秒计时器。

```
stateDiagram-v2
    [*] --> LockScreen : "车机冷启动 (onCreate)"
    LockScreen --> LauncherPage1 : "轻触屏幕任意位置"
    LauncherPage1 --> LockScreen : "点击「锁屏」宫格 或 30s 无操作超时"
    LauncherPageN --> LockScreen : "30s 无操作超时"
    LauncherPage1 --> LauncherPageN : "左右滑动翻页 (ViewPager2)"
    LauncherPageN --> LauncherPage1 : "按物理 Home 键 (onNewIntent)"
    LauncherPage1 --> ThirdPartyApp : "点击应用宫格 (停止并清除 30s 计时)"
    LauncherPageN --> ThirdPartyApp : "点击应用宫格 (停止并清除 30s 计时)"
    ThirdPartyApp --> LauncherPage1 : "按 Home 键返回 (onResume 重启 30s 计时)"
    LauncherPage1 --> LockScreen : "ACC 休眠后亮屏唤醒 (ACTION_SCREEN_ON)"
    LauncherPageN --> LockScreen : "ACC 休眠后亮屏唤醒 (ACTION_SCREEN_ON)"

```

### 2.2 推荐 Android 工程目录结构

```
app/src/main/
├── AndroidManifest.xml
├── java/com/minimalist/carlauncher/
│   ├── MainActivity.kt                  # 唯一桌面 Activity：沉浸式、双层切换、Home 键、触摸重置计时
│   ├── timer/
│   │   └── InactivityTimer.kt           # 主线程 Handler 30 秒无操作倒计时控制器
│   ├── monitor/
│   │   ├── ConnectivityMonitor.kt       # Wi-Fi 与蓝牙状态聚合监听器 + 生命周期注册
│   │   ├── BluetoothStateProvider.kt    # 蓝牙只读状态提供接口（便于适配展锐原厂蓝牙）
│   │   └── ScreenWakeReceiver.kt        # ACC 休眠亮屏唤醒广播监听 (ACTION_SCREEN_ON)
│   ├── data/
│   │   ├── LauncherItem.kt              # 密封类：LockActionItem / AppEntryItem
│   │   ├── AppOrderStore.kt             # SharedPreferences 持久化：排序列表、隐藏应用集合
│   │   └── AppRepository.kt             # 后台扫描 CATEGORY_LAUNCHER + 过滤排序 + 分页切片
│   └── ui/
│       ├── LockScreenController.kt      # 锁屏层视图绑定（状态图标着色、等宽时钟、固定 Logo）
│       ├── LauncherPagerAdapter.kt      # ViewPager2 分页适配器（每页 2x3 六宫格）
│       ├── AppGridAdapter.kt            # 单页 6 格 RecyclerView 适配器 + 点击/长按回调
│       └── AppEditDialog.kt             # 极简深色长按编辑弹窗（置顶/前移/后移/隐藏/恢复隐藏）
└── res/
    ├── drawable/
    │   ├── ic_bluetooth.xml             # VectorDrawable 纯白蓝牙图标
    │   ├── ic_wifi.xml                  # VectorDrawable 纯白 Wi-Fi 图标
    │   ├── ic_lock.xml                  # VectorDrawable 纯白锁屏宫格图标
    │   ├── ic_mercedes_logo.png         # 透明底金属银三叉星徽
    │   ├── bg_app_tile.xml              # 深灰圆角卡片背景 (#1C1C1C + 1dp #2E2E2E 描边)
    │   └── dot_indicator_*.xml          # 底部极简分页圆点指示器
    └── layout/
        ├── activity_main.xml            # 根 FrameLayout（底层 Launcher + 顶层 LockScreen）
        ├── view_lock_screen.xml         # 50%/50% Guideline 严格解耦锁屏布局
        ├── view_launcher.xml            # ViewPager2 + 底部圆点指示器
        ├── item_launcher_page.xml       # 2x3 固定比例六宫格容器
        └── item_app_tile.xml            # 单个应用宫格（图标 + 单行名称）

```

### 2.3 页面一：默认锁屏待机页（Lock Screen）详细设计

![默认锁屏待机页高保真 UI 设计图](assets/lock_screen.png)

#### 视觉与布局约束（防时钟跳动 + 右侧 Logo 绝对定死）

* **背景**：纯黑 `#000000`，全屏沉浸式。

* **左右绝对解耦架构**：根节点使用 `ConstraintLayout`，在水平 `50%` 处放置垂直辅助线 `Guideline`（`layout_constraintGuide_percent="0.5"`）：

  * **左侧容器（状态与时间）**：严格约束在 `startToStartOf="parent"` 与 `endToStartOf="@id/guideline_center"` 之间，内部垂直居中：

    * 顶部状态栏：横向居中排列蓝牙图标与 Wi-Fi 图标（间距 `24dp`）；已连接着纯白 `#FFFFFF`，未连接/关闭着浅灰 `#666666`（或 `alpha = 0.35f`）。

    * 中部主时钟：使用原生 `TextClock`，`format24Hour="HH:mm"`、`format12Hour="HH:mm"`，纯白 `#FFFFFF`，无衬线大号字体（建议基于屏幕高度比例或 `72sp~96sp` 响应式适配），**必须显式设置 `android:fontFeatureSettings="tnum"`**，确保所有数字等宽占位，消除 `14:11` 与 `14:28` 切换时的宽度跳动。

    * 底部日期：`TextClock`，`format24Hour="yyyy年MM月dd日"`（可切换 `yyyy-MM-dd`），浅灰白 `#CCCCCC`，小号字体（`18sp~22sp`）。

  * **右侧容器（奔驰 Logo）**：严格约束在 `startToEndOf="@id/guideline_center"`、`endToEndOf="parent"`、`topToTopOf="parent"`、`bottomToBottomOf="parent"`，**严禁与左侧任何 View 建立相对位置约束**。Logo 使用[原始透明 PNG](assets/ic_mercedes_logo.png)，保留金属高光及阴影，禁用 tint 和重绘，固定宽高比例（高度约为屏幕高度的 `42%~48%`，`scaleType="fitCenter"`），确保无论左侧文字或图标如何刷新，右侧 Logo 坐标绝对静止不动。

* **交互**：顶层 `LockScreenView` 设置全屏点击监听，轻触任意位置立即淡出隐藏（`View.GONE`），同时启动 30 秒无操作倒计时。

### 2.4 页面二：应用启动器页（App Launcher）与长按编辑设计

![应用启动器页高保真 UI 设计图](assets/launcher_ui.jpg)

#### 布局与交互规范

* **背景与沉浸式**：深色极简底色（默认 `#121212` 或 `#000000`），全屏沉浸式，拦截系统返回键（`onBackPressed` 空实现）防止退出桌面。

* **2×3 六宫格分页**：

  * 使用 `ViewPager2` 承载分页，每页固定 `2 行 × 3 列`（共 6 格），四周及宫格间留白充足，整个深灰圆角卡片（`#1C1C1C`，描边 `#2E2E2E`）均为点击热区，便于行车盲操。

  * 底部居中放置极简分页圆点指示器（当前页 `#FFFFFF`，非当前页 `#555555`）；总页数为 1 时可隐藏指示器。

* **固定「锁屏」宫格**：

  * 数据源切片前，强制将 `LockActionItem` 固定插入索引 `0`（第一页第 1 格，若确认选择第 6 格则固定插入索引 `5`），不参与普通应用排序与隐藏。

  * **短按「锁屏」格**：立即停止 30 秒倒计时并切回默认锁屏待机页。

  * **长按「锁屏」格**：弹出「管理已隐藏应用」极简列表弹窗，支持一键恢复被隐藏的系统/第三方应用。

#### 应用筛选、排序与长按编辑机制（`REQ-05`）

* **数据模型与持久化（`AppOrderStore`）**：

  * 使用单个轻量 `SharedPreferences`（`car_launcher_prefs`），不引入 Room/SQLite，确保 APK 体积与冷启动速度最优：

    * `key_pinned_order`：逗号分隔的 `componentName`（`package/activity`）有序列表，记录用户置顶与手动排序结果。

    * `key_hidden_apps`：`StringSet`，记录用户隐藏的 `componentName` 集合。

* **应用加载与排序规则（`AppRepository`）**：

  1. 在子线程查询 `PackageManager.queryIntentActivities(Intent(ACTION_MAIN).addCategory(CATEGORY_LAUNCHER), 0)`。

  2. 自动过滤本应用自身包名（`context.packageName`）以及 `key_hidden_apps` 中的应用。

  3. 排序优先级：优先按 `key_pinned_order` 中的顺序排列；未在排序表中的新安装应用按应用标签（Label）自然排序追加至末尾。

  4. 图标在后台线程解码并统一缩放缓存至固定尺寸（如 `96×96px`），避免 SC9863A 内存抖动。

  5. 监听 `ACTION_PACKAGE_ADDED` / `ACTION_PACKAGE_REMOVED` 动态刷新列表。

* **长按编辑交互（与常见 Launcher 一致）**：

  * 长按任意普通应用宫格，弹出极简深色操作菜单（大按钮，适配车机触控）：

    1. **置顶到首页**：移至应用列表首位（紧随固定「锁屏」格之后）。

    2. **向前移动一位 / 向后移动一位**：精细调整宫格位置，即时持久化并刷新当前页。

    3. **隐藏此应用**：加入 `key_hidden_apps` 并从六宫格移除（可随时通过长按「锁屏」格恢复）。

  * 弹窗打开期间同样受 `dispatchTouchEvent` 约束，每次操作重置 30 秒无操作倒计时。

### 2.5 物理 Home 键行为与 30 秒自动锁屏边界（`REQ-06`、`REQ-07`）

* **物理 Home 键规则（`onNewIntent`）**：

  * `MainActivity` 声明 `android:launchMode="singleTask"`。当用户已在桌面中再次按下车机物理 Home 键时，系统回调 `onNewIntent(intent)`：

    * 若当前处于**应用启动器层**且 `viewPager.currentItem > 0`（第 2 页及以上）：执行 `viewPager.setCurrentItem(0, true)` 平滑回到第 1 页，并重置 30 秒倒计时。

    * 若当前已在启动器第 1 页：**保持在第 1 页，不触发锁屏**（手动锁屏严格由点击「锁屏」宫格触发）。

    * 若当前处于第三方应用按 Home 键返回桌面：触发 `onResume()`，若处于启动器层则自动回到可见态并重新启动 30 秒倒计时。

* **30 秒无操作计时边界**：

  * **启动条件**：`isResumed == true && !isLockScreenVisible`。

  * **重置条件**：`dispatchTouchEvent(ev)` 收到任意触摸事件且 `!isLockScreenVisible` 时，先 `removeCallbacks` 再延迟 30,000ms 重投。

  * **强制停止条件**：`onPause()`、`onStop()`、进入锁屏页、或启动第三方应用时，必须立即 `removeCallbacks`，严禁在后台触发锁屏打断高德地图等导航界面。

### 2.6 ACC 休眠唤醒与沉浸式防弹回设计（`REQ-08`）

* **ACC 休眠唤醒自动回锁屏**：

  * 展锐车机熄火通常进入浅睡/深睡（不杀进程），次日通电亮屏不会重新触发 `onCreate()`。

  * 在 `MainActivity` 中动态注册 `BroadcastReceiver` 监听 `Intent.ACTION_SCREEN_ON`（仅在内存进程存活期间生效，无需静态注册或常驻 Service）。

  * 收到 `ACTION_SCREEN_ON` 时：仅当 `MainActivity` 当前处于栈顶/前台（或即将恢复前台，避免打断挂在后台恢复的导航应用）时，将视图切换至「默认锁屏待机页」并刷新蓝牙/Wi-Fi 状态。

* **沉浸式全屏防弹回**：

  * 封装 `applyImmersiveMode()`（Android 10 使用 `SYSTEM_UI_FLAG_IMMERSIVE_STICKY | FULLSCREEN | HIDE_NAVIGATION | LAYOUT_STABLE | LAYOUT_HIDE_NAVIGATION | LAYOUT_FULLSCREEN`）。

  * 在 `onCreate()`、`onResume()` 以及 **`onWindowFocusChanged(hasFocus: Boolean)`**（当 `hasFocus == true` 时）均调用 `applyImmersiveMode()`，确保音量条、空调浮窗或倒车影像退出后系统栏不会滞留屏幕。

### 2.7 展锐车机蓝牙与 Wi-Fi 只读兼容方案（`REQ-09`）

#### 兼容性风险与应对架构

展锐公版车机（`s9863a1h10`）常见由原厂蓝牙模块/MCU 接管通话与 A2DP 音频，标准 `BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED` 广播在部分固件上可能延迟或缺失。为此设计可插拔的 **`BluetoothStateProvider`** 接口，采用**三层只读联合判定**（严禁调用 `enable()`、`disable()`、`startDiscovery()`）：

1. **实时广播层**：动态注册 `BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED`、`BluetoothAdapter.ACTION_STATE_CHANGED`、`BluetoothDevice.ACTION_ACL_CONNECTED`、`BluetoothDevice.ACTION_ACL_DISCONNECTED`。

2. **主动状态校验层（`onResume` & 锁屏展示时触发）**：

   * 调用 `BluetoothAdapter.getDefaultAdapter()` 检查 `isEnabled` 与 `getProfileConnectionState(BluetoothProfile.A2DP)` / `HEADSET` / `A2DP_SINK`（车机端常为 `A2DP_SINK` = 11、`HEADSET_CLIENT` = 16，需兼容反射或标准常量检查）。

   * 补充检查 `AudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)` 中是否存在 `TYPE_BLUETOOTH_A2DP` / `TYPE_BLUETOOTH_SCO` 活跃外设，作为只读兜底信号。

3. **原厂扩展预留层**：`BluetoothStateProvider` 独立封装，若实机测试发现展锐固件使用私有广播（例如原厂蓝牙服务发送的自定义 Action），仅需在该类追加一个只读 Action 监听即可，无需改动 UI 层代码。

* **Wi-Fi 只读监听**：动态注册 `WifiManager.NETWORK_STATE_CHANGED_ACTION` 与 `ConnectivityManager.CONNECTIVITY_ACTION`，并结合 `ConnectivityManager.getNetworkCapabilities(activeNetwork)?.hasTransport(TRANSPORT_WIFI)` 在 `onResume` 主动校对。

### 2.8 核心配置模板（`AndroidManifest.xml`）

```
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <!-- 仅声明最小化只读状态权限，严禁申请定位、存储、蓝牙管理等无关权限 -->
    <uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.BLUETOOTH" />

    <application
        android:allowBackup="false"
        android:hardwareAccelerated="true"
        android:label="@string/app_name"
        android:supportsRtl="false"
        android:theme="@style/Theme.MinimalistCarLauncher">

        <activity
            android:name=".MainActivity"
            android:configChanges="orientation|screenSize|keyboardHidden|uiMode"
            android:exported="true"
            android:launchMode="singleTask"
            android:screenOrientation="landscape"
            android:stateNotNeeded="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.HOME" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

    </application>
</manifest>

```

### 2.9 性能与包体积约束（`REQ-10`）

* **依赖精简**：仅引入 `androidx.core:core-ktx`、`androidx.appcompat:appcompat`（或直接继承 `FragmentActivity` 进一步减重）、`androidx.constraintlayout:constraintlayout`、`androidx.viewpager2:viewpager2`、`androidx.recyclerview:recyclerview`。

* **构建压缩**：Release 构建强制启用 `isMinifyEnabled = true`、`isShrinkResources = true`，`ndk.abiFilters += "arm64-v8a"`，目标 APK 体积控制在 `2MB~5MB` 以内。

* **零常驻后台**：不使用 `Service`、`WorkManager` 或 `AlarmManager`；`onStop()` 时注销非必要动态监听，确保切入高德地图等重型导航软件后本桌面几乎零 CPU 占用。

## 第三部分：验收标准与测试用例矩阵（Acceptance Criteria）

| 用例 ID | 关联需求 | 测试场景与操作步骤 | 预期结果 | 验收勾选 | 
| ----- | ----- | ----- | ----- | ----- | 
| `AC-01` | `REQ-01` `REQ-02` | 设为默认桌面后冷启动车机，观察锁屏页排版并等待分钟跳变（如 `14:19` → `14:20`）。 | 直接进入纯黑全屏锁屏页，无系统栏；时钟等宽无左右抖动，右侧奔驰 Logo 位置纹丝不动。 | \[ \] 通过 | 
| `AC-02` | `REQ-09` | 在锁屏页停留，分别操作手机连接/断开车机蓝牙、车机连接/断开 Wi-Fi。 | 对应图标在纯白 `#FFFFFF` 与浅灰 `#666666` 间实时准确切换，原厂蓝牙电话/音乐不受干扰。 | \[ \] 通过 | 
| `AC-03` | `REQ-01` `REQ-03` | 轻触锁屏页任意位置；应用总数超过 6 个时左右滑动翻页。 | 立即无闪烁进入 2×3 六宫格桌面；翻页流畅，底部圆点指示器同步高亮。 | \[ \] 通过 | 
| `AC-04` | `REQ-05` | 长按某应用宫格执行「置顶」「移动」「隐藏」；长按「锁屏」格执行「恢复隐藏应用」并重启车机。 | 排序与隐藏实时生效，原厂杂项可彻底隐藏，冷启动重启后自定义配置完整保留。 | \[ \] 通过 | 
| `AC-05` | `REQ-04` `REQ-06` | 滑动到六宫格第 2 页后按物理 Home 键；回到第 1 页后再次按物理 Home 键；最后点击「锁屏」宫格。 | 第 2 页按 Home 回到第 1 页；第 1 页按 Home 不锁屏；点击「锁屏」宫格立即切回锁屏页。 | \[ \] 通过 | 
| `AC-06` | `REQ-07` | 在启动器页静置 30 秒；重新进入并在第 20 秒滑动屏幕观察是否重置；打开高德地图停留超过 1 分钟。 | 静置 30 秒自动锁屏；中途触摸正确重新计时；第三方 App 在前台时绝不后台误触发锁屏。 | \[ \] 通过 | 
| `AC-07` | `REQ-08` | 车机 ACC 断电休眠后再通电亮屏；在桌面唤出空调/音量浮窗或挂倒挡退出倒车影像。 | 休眠唤醒后自动回到锁屏待机页；浮窗/倒车影像退出后顶部状态栏与底部导航栏自动重新隐藏。 | \[ \] 通过 | 
| `AC-08` | `REQ-10` | 检查 Release APK 体积、权限清单与运行期进程状态（`adb shell dumpsys activity services`）。 | APK < 5MB，无多余敏感权限，无常驻后台 Service，低配 SC9863A 车机滑动流畅无卡顿。 | \[ \] 通过 | 
