package com.minimalist.carlauncher.data

import android.content.Context

/**
 * 极简 SharedPreferences 持久化：桌面上用户添加的应用列表（有序）。
 * 不引入 Room/SQLite，保证冷启动速度与包体积。
 */
class AppOrderStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** 桌面上已添加的应用 componentName 有序列表，默认空（一个都不显示） */
    fun loadHomeApps(): List<String> {
        val raw = prefs.getString(KEY_HOME_APPS, null) ?: return emptyList()
        return raw.split(SEPARATOR).filter { it.isNotEmpty() }
    }

    fun saveHomeApps(order: List<String>) {
        prefs.edit().putString(KEY_HOME_APPS, order.joinToString(SEPARATOR)).apply()
    }

    private companion object {
        const val PREFS_NAME = "car_launcher_prefs"
        const val KEY_HOME_APPS = "key_home_apps"
        const val SEPARATOR = ","
    }
}
