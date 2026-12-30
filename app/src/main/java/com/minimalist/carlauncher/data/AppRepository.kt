package com.minimalist.carlauncher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import com.minimalist.carlauncher.R
import com.minimalist.carlauncher.data.LauncherItem.AppEntryItem
import java.text.Collator
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 后台扫描所有 CATEGORY_LAUNCHER 应用，并在子线程把图标统一缩放缓存为固定尺寸，
 * 避免低配车机（SC9863A）主线程解码大图标造成内存抖动。
 */
class AppRepository(private val context: Context) {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    /** 扫描全部可启动应用（排除自身），按标签自然排序，回调在主线程 */
    fun loadAllApps(onLoaded: (List<AppEntryItem>) -> Unit) {
        executor.execute {
            val apps = queryAllLaunchableApps()
            val collator = Collator.getInstance(Locale.getDefault())
            val sorted = apps.sortedWith(Comparator { a, b -> collator.compare(a.label, b.label) })
            mainHandler.post { onLoaded(sorted) }
        }
    }

    private fun queryAllLaunchableApps(): List<AppEntryItem> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = context.packageManager.queryIntentActivities(intent, 0)
        val result = ArrayList<AppEntryItem>(resolveInfos.size)
        for (info in resolveInfos) {
            val activityInfo = info.activityInfo ?: continue
            // 排除本应用自身
            if (activityInfo.packageName == context.packageName) continue
            val componentName = ComponentName(activityInfo.packageName, activityInfo.name)
            try {
                result += buildEntry(componentName)
            } catch (e: Exception) {
                // 个别应用在展锐固件上可能取图标异常，跳过即可，不能影响整体列表
            }
        }
        return result
    }

    private fun buildEntry(componentName: ComponentName): AppEntryItem {
        val packageManager = context.packageManager
        val activityInfo = packageManager.getActivityInfo(componentName, 0)
        val iconSize = context.resources.getDimensionPixelSize(R.dimen.app_icon_size)
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(componentName)
            .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return AppEntryItem(
            componentName = componentName.flattenToString(),
            label = activityInfo.loadLabel(packageManager).toString(),
            icon = scaleIcon(activityInfo.loadIcon(packageManager), iconSize),
            intent = intent
        )
    }

    private fun scaleIcon(source: Drawable, size: Int): Drawable {
        if (size <= 0) return source
        if (source is BitmapDrawable) {
            val bitmap = source.bitmap
            if (bitmap.width == size && bitmap.height == size) return source
        }
        val scaled = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(scaled)
        source.setBounds(0, 0, size, size)
        source.draw(canvas)
        return BitmapDrawable(context.resources, scaled)
    }

    companion object {
        const val PER_PAGE_COUNT = 6
    }
}
