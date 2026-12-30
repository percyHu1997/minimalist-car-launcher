package com.minimalist.carlauncher.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper

/**
 * Wi-Fi 与蓝牙状态聚合监听：
 * - Wi-Fi：NetworkCallback（API 29 上 CONNECTIVITY_ACTION 已不可靠）+ WifiManager 网络状态广播
 * - 蓝牙：委托给可插拔的 [BluetoothStateProvider]，只读
 */
class ConnectivityMonitor(
    context: Context,
    private val bluetoothProvider: BluetoothStateProvider,
    private val onStateChanged: (bluetoothConnected: Boolean, wifiConnected: Boolean) -> Unit
) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val connectivityManager =
        appContext.getSystemService(ConnectivityManager::class.java)
    private val wifiManager = appContext.getSystemService(WifiManager::class.java)

    private var started = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            notifyState()
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = notifyState()
        override fun onLost(network: Network) = notifyState()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) =
            notifyState()
    }

    fun start() {
        if (started) return
        started = true
        try {
            appContext.registerReceiver(receiver, IntentFilter(WifiManager.NETWORK_STATE_CHANGED_ACTION))
        } catch (e: Exception) {
            // 忽略注册失败，后续仍有主动校验兜底
        }
        bluetoothProvider.registerReceiver(appContext, receiver)
        try {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        } catch (e: Exception) {
            // 忽略
        }
        notifyState()
    }

    fun stop() {
        if (!started) return
        started = false
        try {
            appContext.unregisterReceiver(receiver)
        } catch (e: Exception) {
            // 忽略
        }
        bluetoothProvider.unregisterReceiver(appContext, receiver)
        try {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        } catch (e: Exception) {
            // 忽略
        }
    }

    /** onResume、锁屏展示时主动校对 */
    fun refresh() {
        notifyState()
    }

    private fun notifyState() {
        val bluetoothConnected = bluetoothProvider.isBluetoothConnected()
        val wifiConnected = isWifiConnected()
        mainHandler.post { onStateChanged(bluetoothConnected, wifiConnected) }
    }

    private fun isWifiConnected(): Boolean {
        val manager = connectivityManager ?: return false
        return try {
            val network = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(network) ?: return false
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (e: Exception) {
            // 兜底：读 WifiManager 连接信息（不读取 SSID，避免定位权限）
            try {
                val info = wifiManager?.connectionInfo ?: return false
                (wifiManager?.isWifiEnabled == true) && info.networkId != -1
            } catch (e2: Exception) {
                false
            }
        }
    }
}
