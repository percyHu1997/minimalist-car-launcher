package com.minimalist.carlauncher.monitor

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * 蓝牙只读状态提供接口。
 * 展锐公版车机可能由原厂蓝牙服务接管连接，若实机发现私有广播，只需在此实现类追加只读 Action，
 * 不需要改动任何 UI 层代码。
 */
interface BluetoothStateProvider {

    /** 是否存在已连接的蓝牙外设（音频链路） */
    fun isBluetoothConnected(): Boolean

    /** 动态注册只读状态广播，严禁在此处调用 enable/disable/startDiscovery */
    fun registerReceiver(context: Context, receiver: BroadcastReceiver)

    fun unregisterReceiver(context: Context, receiver: BroadcastReceiver)
}

/**
 * 默认实现：三层只读联合判定
 * 1. 实时广播层：由 [ConnectivityMonitor] 统一注册的 receiver 驱动
 * 2. 主动状态校验层：Profile 连接态 + AudioManager 输出设备兜底
 * 3. 原厂扩展预留层：见 [EXTRA_ACTIONS]
 */
class DefaultBluetoothStateProvider(context: Context) : BluetoothStateProvider {

    private val appContext = context.applicationContext

    override fun isBluetoothConnected(): Boolean {
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return false
        if (!adapter.isEnabled) return false
        return try {
            hasConnectedProfile(adapter) || hasBluetoothAudioOutput()
        } catch (e: SecurityException) {
            false
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 读取 Profile 连接状态。调用已做异常兜底：车机为 Android 10，仅需 BLUETOOTH 权限；
     * API 31+ 才要求 BLUETOOTH_CONNECT，按需求文档不申请该权限，故此处抑制静态检查。
     */
    @SuppressLint("MissingPermission", "WrongConstant")
    private fun hasConnectedProfile(adapter: BluetoothAdapter): Boolean {
        // 部分常量（A2DP_SINK=11、HEADSET_CLIENT=16）未公开在 SDK 常量表中，这里直接用标准数值
        val profiles = intArrayOf(
            BluetoothProfile.A2DP,
            BluetoothProfile.HEADSET,
            PROFILE_A2DP_SINK,
            PROFILE_HEADSET_CLIENT
        )
        return profiles.any { profile ->
            try {
                adapter.getProfileConnectionState(profile) == BluetoothProfile.STATE_CONNECTED
            } catch (e: Exception) {
                false
            }
        }
    }

    /** 部分展锐固件 Profile 状态不刷新，用音频输出设备作为只读兜底信号 */
    private fun hasBluetoothAudioOutput(): Boolean {
        val audioManager = appContext.getSystemService(AudioManager::class.java) ?: return false
        return try {
            audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { device ->
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
        } catch (e: Exception) {
            false
        }
    }

    override fun registerReceiver(context: Context, receiver: BroadcastReceiver) {
        val filter = IntentFilter()
        BASE_ACTIONS.forEach { filter.addAction(it) }
        EXTRA_ACTIONS.forEach { filter.addAction(it) }
        try {
            context.registerReceiver(receiver, filter)
        } catch (e: Exception) {
            // 个别固件对受保护广播注册抛异常，降级为仅主动校验
        }
    }

    override fun unregisterReceiver(context: Context, receiver: BroadcastReceiver) {
        try {
            context.unregisterReceiver(receiver)
        } catch (e: Exception) {
            // 重复注销忽略
        }
    }

    companion object {
        /** 车机端常见角色：A2DP Sink = 11，Headset Client = 16 */
        private const val PROFILE_A2DP_SINK = 11
        private const val PROFILE_HEADSET_CLIENT = 16

        /** 标准只读广播 */
        private val BASE_ACTIONS = arrayOf(
            BluetoothAdapter.ACTION_STATE_CHANGED,
            BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothDevice.ACTION_ACL_CONNECTED,
            BluetoothDevice.ACTION_ACL_DISCONNECTED,
            BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED,
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED
        )

        /** 原厂扩展预留层：实机发现展锐私有广播时在此追加 Action 即可 */
        private val EXTRA_ACTIONS = emptyList<String>()
    }
}
