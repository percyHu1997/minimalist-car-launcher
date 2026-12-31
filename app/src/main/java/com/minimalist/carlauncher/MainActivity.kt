package com.minimalist.carlauncher

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import com.minimalist.carlauncher.monitor.GpsCourseMonitor
import com.minimalist.carlauncher.ui.CompassView
import com.minimalist.carlauncher.roads.RoadBackground
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDialog
import androidx.viewpager2.widget.ViewPager2
import com.minimalist.carlauncher.data.AppOrderStore
import com.minimalist.carlauncher.data.AppRepository
import com.minimalist.carlauncher.data.LauncherItem
import com.minimalist.carlauncher.data.LauncherItem.AppEntryItem
import com.minimalist.carlauncher.monitor.ConnectivityMonitor
import com.minimalist.carlauncher.monitor.DefaultBluetoothStateProvider
import com.minimalist.carlauncher.monitor.ScreenWakeReceiver
import com.minimalist.carlauncher.timer.InactivityTimer
import com.minimalist.carlauncher.ui.AppEditDialog
import com.minimalist.carlauncher.ui.AppListDialog
import com.minimalist.carlauncher.ui.LauncherPagerAdapter
import com.minimalist.carlauncher.ui.LockScreenController

/**
 * 唯一桌面 Activity：承载锁屏层与启动器层，负责沉浸式、Home 键分页、30 秒无操作计时、
 * ACC 亮屏回锁屏与长按编辑等全部交互。
 */
class MainActivity : AppCompatActivity() {

    private lateinit var roads: RoadBackground
    private lateinit var gps: GpsCourseMonitor
    private val locationPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (isActivityResumed && isLockScreenVisible) gps.start()
    }

    private lateinit var lockScreenView: View
    private lateinit var viewPager: ViewPager2
    private lateinit var dotsContainer: LinearLayout
    private lateinit var lockScreenController: LockScreenController
    private lateinit var pagerAdapter: LauncherPagerAdapter
    private lateinit var inactivityTimer: InactivityTimer
    private lateinit var connectivityMonitor: ConnectivityMonitor
    private lateinit var screenWakeReceiver: ScreenWakeReceiver
    private lateinit var appOrderStore: AppOrderStore
    private lateinit var repository: AppRepository

    private var allApps: List<AppEntryItem> = emptyList()
    private var editDialog: AppCompatDialog? = null
    private var isLockScreenVisible = true
    private var isActivityResumed = false
    private var hasPaused = false
    private var lastScreenOnAt = 0L
    private var lastTouchResetAt = 0L

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REMOVED,
                Intent.ACTION_PACKAGE_CHANGED,
                Intent.ACTION_PACKAGE_REPLACED -> reloadApps()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        appOrderStore = AppOrderStore(this)
        repository = AppRepository(this)
        bindViews()
        setupLockScreen()
        setupBehavior()
        setupLauncher()
        reloadApps()
        applyImmersiveMode()
    }

    private fun bindViews() {
        lockScreenView = findViewById(R.id.lock_screen_view)
        viewPager = findViewById(R.id.view_pager)
        dotsContainer = findViewById(R.id.dots_indicator)
    }

    private fun setupBehavior() {
        inactivityTimer = InactivityTimer { showLockScreen() }
        connectivityMonitor = ConnectivityMonitor(
            this,
            DefaultBluetoothStateProvider(this)
        ) { bluetoothConnected, wifiConnected ->
            lockScreenController.updateStatus(bluetoothConnected, wifiConnected)
        }
        // 亮屏时若本桌面正在前台，立即回到锁屏页；不在前台则只记录时间，由 onResume 判定
        screenWakeReceiver = ScreenWakeReceiver {
            lastScreenOnAt = SystemClock.elapsedRealtime()
            if (isActivityResumed && !isLockScreenVisible) {
                showLockScreen()
            }
        }
        screenWakeReceiver.register(this)
    }

    private fun setupLockScreen() {
        val compass = findViewById<CompassView>(R.id.compass)
        roads = findViewById(R.id.road_background)
        gps = GpsCourseMonitor(this, compass::display, roads::fix, roads::stale)
        compass.setOnClickListener { enterLauncher() }
        compass.setOnLongClickListener {
            val settings = if (!hasPreciseLocation()) {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            } else {
                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            }
            try {
                startActivity(settings)
            } catch (_: android.content.ActivityNotFoundException) {
                Toast.makeText(this, R.string.location_help, Toast.LENGTH_LONG).show()
            }
            true
        }
        lockScreenController = LockScreenController(lockScreenView)
        lockScreenController.applyDesignMetrics()
        lockScreenController.setOnTapListener { enterLauncher() }
        lockScreenView.visibility = View.VISIBLE
        lockScreenView.alpha = 1f
    }

    private fun hasPreciseLocation() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun startCompass() {
        if (!isActivityResumed || !isLockScreenVisible) return
        val preferences = getPreferences(MODE_PRIVATE)
        if (hasPreciseLocation()) {
            gps.start()
        } else if (!preferences.getBoolean("askedForLocation", false)) {
            preferences.edit().putBoolean("askedForLocation", true).apply()
            locationPermissions.launch(arrayOf(
                Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION
            ))
        }
    }

    private fun setupLauncher() {
        pagerAdapter = LauncherPagerAdapter(::onTileClick, ::onTileLongClick)
        viewPager.adapter = pagerAdapter
        viewPager.offscreenPageLimit = 1
        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateDotSelection(position)
            }
        })
    }

    override fun onStart() {
        super.onStart()
        connectivityMonitor.start()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        registerReceiver(packageChangeReceiver, filter)
    }

    override fun onResume() {
        super.onResume()
        isActivityResumed = true
        startCompass()
        applyImmersiveMode()
        connectivityMonitor.refresh()
        val screenJustOn = SystemClock.elapsedRealtime() - lastScreenOnAt < SCREEN_ON_GUARD_MILLIS
        if (screenJustOn && !isLockScreenVisible) {
            // ACC 休眠唤醒后回到锁屏待机页
            showLockScreen(animate = false)
        } else if (hasPaused) {
            hasPaused = false
            if (!isLockScreenVisible) {
                if (viewPager.currentItem != 0) {
                    viewPager.setCurrentItem(0, false)
                }
                startInactivityTimer()
            }
        } else if (!isLockScreenVisible) {
            startInactivityTimer()
        }
    }

    override fun onPause() {
        super.onPause()
        isActivityResumed = false
        gps.stop()
        roads.stop()
        hasPaused = true
        // 退入后台或进入第三方应用，立即停止计时，严禁后台误锁屏
        inactivityTimer.stop()
    }

    override fun onStop() {
        super.onStop()
        connectivityMonitor.stop()
        try {
            unregisterReceiver(packageChangeReceiver)
        } catch (e: Exception) {
            // 忽略
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        screenWakeReceiver.unregister(this)
        inactivityTimer.stop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // 空调/音量浮窗或倒车影像退出后，系统栏可能残留在屏幕上，重新刷新沉浸式
        if (hasFocus) {
            applyImmersiveMode()
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (isLockScreenVisible) return
        // 物理 Home 键：第 2 页及以上平滑回第 1 页；已在第 1 页则保持，绝不锁屏
        if (viewPager.currentItem != 0) {
            viewPager.setCurrentItem(0, true)
        }
        startInactivityTimer()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // 拦截返回键，防止退出桌面
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (isActivityResumed && !isLockScreenVisible) {
            val now = SystemClock.uptimeMillis()
            val isEdgeEvent = ev.actionMasked == MotionEvent.ACTION_DOWN ||
                ev.actionMasked == MotionEvent.ACTION_UP
            if (isEdgeEvent || now - lastTouchResetAt > TOUCH_RESET_INTERVAL_MILLIS) {
                lastTouchResetAt = now
                inactivityTimer.reset()
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
    }

    private fun enterLauncher() {
        if (!isLockScreenVisible) return
        isLockScreenVisible = false
        gps.stop()
        roads.stop()
        lockScreenView.animate()
            .alpha(0f)
            .setDuration(FADE_DURATION_MILLIS)
            .withEndAction { lockScreenView.visibility = View.GONE }
            .start()
        startInactivityTimer()
    }

    private fun showLockScreen(animate: Boolean = true) {
        inactivityTimer.stop()
        dismissEditDialog()
        connectivityMonitor.refresh()
        if (isLockScreenVisible) return
        isLockScreenVisible = true
        startCompass()
        lockScreenView.animate().cancel()
        lockScreenView.visibility = View.VISIBLE
        if (animate) {
            lockScreenView.alpha = 0f
            lockScreenView.animate().alpha(1f).setDuration(FADE_DURATION_MILLIS).start()
        } else {
            lockScreenView.alpha = 1f
        }
    }

    private fun startInactivityTimer() {
        if (isActivityResumed && !isLockScreenVisible) {
            inactivityTimer.reset()
        }
    }

    private fun onTileClick(item: LauncherItem) {
        when (item) {
            is LauncherItem.LockActionItem -> showLockScreen()
            is LauncherItem.AllAppsItem -> showAllAppsDialog()
            is LauncherItem.AddAppItem -> showAddAppsDialog()
            is AppEntryItem -> launchApp(item)
        }
    }

    private fun launchApp(item: AppEntryItem) {
        // 点击应用宫格时停止并清除 30 秒计时
        inactivityTimer.stop()
        try {
            startActivity(item.intent)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.app_launch_failed, item.label), Toast.LENGTH_SHORT)
                .show()
        }
    }

    private fun onTileLongClick(item: LauncherItem) {
        inactivityTimer.reset()
        when (item) {
            // 长按固定功能格直接进入桌面应用管理
            is LauncherItem.LockActionItem, is LauncherItem.AddAppItem -> showAddAppsDialog()
            is LauncherItem.AllAppsItem -> showAllAppsDialog()
            is AppEntryItem -> editDialog = AppEditDialog.showEditActions(
                this,
                item.label,
                { inactivityTimer.reset() }
            ) { action ->
                handleEditAction(item, action)
            }
        }
    }

    /** 「全部应用」：列出所有应用，点击直接打开 */
    private fun showAllAppsDialog() {
        editDialog = AppListDialog.show(
            this,
            getString(R.string.all_apps_title),
            allApps,
            AppListDialog.Mode.LAUNCH,
            emptySet(),
            { inactivityTimer.reset() },
            { app -> launchApp(app) }
        )
    }

    /** 「添加」：勾选管理桌面上显示的应用 */
    private fun showAddAppsDialog() {
        if (allApps.isEmpty()) {
            reloadApps()
            return
        }
        editDialog = AppListDialog.show(
            this,
            getString(R.string.add_apps_title),
            allApps,
            AppListDialog.Mode.MANAGE,
            appOrderStore.loadHomeApps().toSet(),
            { inactivityTimer.reset() }
        ) { selected ->
            // 保留已有顺序，新勾选的按应用列表顺序追加到末尾
            val existing = appOrderStore.loadHomeApps().filter { selected.contains(it) }
            val added = allApps.map { it.componentName }
                .filter { selected.contains(it) && !existing.contains(it) }
            appOrderStore.saveHomeApps(existing + added)
            reloadApps()
        }
    }

    private fun dismissEditDialog() {
        editDialog?.dismiss()
        editDialog = null
    }

    private fun handleEditAction(item: AppEntryItem, action: AppEditDialog.EditAction) {
        val order = resolveHomeApps().map { it.componentName }.toMutableList()
        val index = order.indexOf(item.componentName)
        if (index < 0) return
        when (action) {
            AppEditDialog.EditAction.PIN_TO_FIRST -> {
                order.removeAt(index)
                order.add(0, item.componentName)
                saveHomeApps(order)
            }
            AppEditDialog.EditAction.MOVE_FORWARD -> {
                if (index > 0) {
                    order.removeAt(index)
                    order.add(index - 1, item.componentName)
                    saveHomeApps(order)
                }
            }
            AppEditDialog.EditAction.MOVE_BACKWARD -> {
                if (index < order.size - 1) {
                    order.removeAt(index)
                    order.add(index + 1, item.componentName)
                    saveHomeApps(order)
                }
            }
            AppEditDialog.EditAction.REMOVE -> {
                order.removeAt(index)
                saveHomeApps(order)
            }
        }
    }

    private fun saveHomeApps(order: List<String>) {
        appOrderStore.saveHomeApps(order)
        reloadApps()
    }

    private fun resolveHomeApps(): List<AppEntryItem> {
        return appOrderStore.loadHomeApps().mapNotNull { componentName ->
            allApps.firstOrNull { it.componentName == componentName }
        }
    }

    private fun reloadApps() {
        repository.loadAllApps { loaded ->
            if (isFinishing || isDestroyed) return@loadAllApps
            allApps = loaded
            rebuildPages()
        }
    }

    private fun rebuildPages() {
        // 固定顺序：锁屏 → 用户添加的应用 → 全部应用 → 添加
        val items = ArrayList<LauncherItem>(allApps.size + 3)
        items.add(LauncherItem.LockActionItem)
        items.addAll(resolveHomeApps())
        items.add(LauncherItem.AllAppsItem)
        items.add(LauncherItem.AddAppItem)
        val pages = items.chunked(AppRepository.PER_PAGE_COUNT).map { page ->
            val padded = ArrayList<LauncherItem?>(AppRepository.PER_PAGE_COUNT)
            padded.addAll(page)
            repeat(AppRepository.PER_PAGE_COUNT - page.size) { padded.add(null) }
            padded
        }
        pagerAdapter.submitPages(pages)
        buildDots(pages.size)
        val target = viewPager.currentItem.coerceIn(0, pages.size - 1)
        viewPager.setCurrentItem(target, false)
        updateDotSelection(target)
    }

    private fun buildDots(pageCount: Int) {
        dotsContainer.removeAllViews()
        if (pageCount <= 1) {
            dotsContainer.visibility = View.GONE
            return
        }
        dotsContainer.visibility = View.VISIBLE
        val size = resources.getDimensionPixelSize(R.dimen.dot_size)
        val margin = resources.getDimensionPixelSize(R.dimen.dot_margin)
        repeat(pageCount) {
            val dot = View(this)
            val layoutParams = LinearLayout.LayoutParams(size, size)
            layoutParams.marginStart = margin
            layoutParams.marginEnd = margin
            dot.layoutParams = layoutParams
            dot.setBackgroundResource(R.drawable.dot_indicator_off)
            dotsContainer.addView(dot)
        }
    }

    private fun updateDotSelection(selected: Int) {
        for (index in 0 until dotsContainer.childCount) {
            dotsContainer.getChildAt(index).setBackgroundResource(
                if (index == selected) R.drawable.dot_indicator_on else R.drawable.dot_indicator_off
            )
        }
    }

    private companion object {
        const val FADE_DURATION_MILLIS = 150L
        const val TOUCH_RESET_INTERVAL_MILLIS = 1_000L
        const val SCREEN_ON_GUARD_MILLIS = 3_000L
    }
}
