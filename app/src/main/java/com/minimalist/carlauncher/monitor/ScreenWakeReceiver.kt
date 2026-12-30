package com.minimalist.carlauncher.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter

/**
 * ACC 休眠亮屏唤醒监听（ACTION_SCREEN_ON）。
 * 仅在进程存活期间动态注册，不使用静态注册与常驻 Service。
 */
class ScreenWakeReceiver(private val onScreenOn: () -> Unit) : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_SCREEN_ON) {
            onScreenOn()
        }
    }

    fun register(context: Context) {
        try {
            context.registerReceiver(this, IntentFilter(Intent.ACTION_SCREEN_ON))
        } catch (e: Exception) {
            // 忽略
        }
    }

    fun unregister(context: Context) {
        try {
            context.unregisterReceiver(this)
        } catch (e: Exception) {
            // 重复注销忽略
        }
    }
}
