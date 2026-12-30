package com.minimalist.carlauncher.data

import android.content.Intent
import android.graphics.drawable.Drawable

/** 六宫格中的一个格子：固定功能格，或用户添加到桌面的应用 */
sealed class LauncherItem {

    /** 固定「锁屏」宫格，永远在第一页第一格 */
    object LockActionItem : LauncherItem()

    /** 固定「全部应用」宫格，在序列倒数第二格，点击查看全部应用列表 */
    object AllAppsItem : LauncherItem()

    /** 固定「添加」宫格，在序列最后一格，点击添加应用到桌面 */
    object AddAppItem : LauncherItem()

    /** 普通应用宫格 */
    data class AppEntryItem(
        val componentName: String,
        val label: String,
        val icon: Drawable,
        val intent: Intent
    ) : LauncherItem()
}
