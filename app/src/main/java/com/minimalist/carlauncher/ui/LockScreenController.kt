package com.minimalist.carlauncher.ui

import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import androidx.core.view.doOnLayout
import com.minimalist.carlauncher.R

/**
 * 锁屏待机页视图绑定：负责状态图标着色、按屏幕高度比例排版，以及点击回调。
 * 时钟由 TextClock 自行驱动，等宽字体在 XML 中通过 fontFeatureSettings="tnum" 保证。
 */
class LockScreenController(private val rootView: View) {

    private val bluetoothIcon: ImageView = rootView.findViewById(R.id.icon_bluetooth)
    private val wifiIcon: ImageView = rootView.findViewById(R.id.icon_wifi)
    private val clockRow: LinearLayout = rootView.findViewById(R.id.clock_row)
    private val clockTime: TextClock = rootView.findViewById(R.id.clock_time)
    private val clockSeconds: TextClock = rootView.findViewById(R.id.clock_seconds)
    private val clockDate: TextClock = rootView.findViewById(R.id.clock_date)

    private val connectedAlpha = 1f
    private val disconnectedAlpha = 0.35f

    /**
     * 按屏幕高度比例排版：1024×600 与 1280×720 下视觉比例一致，
     * 数值取自高保真设计图（设计稿为 2720×1530，等比换算）。
     */
    fun applyDesignMetrics() {
        val heightPx = rootView.resources.displayMetrics.heightPixels.toFloat()
        clockTime.setTextSize(TypedValue.COMPLEX_UNIT_PX, heightPx * CLOCK_RATIO)
        clockSeconds.setTextSize(TypedValue.COMPLEX_UNIT_PX, heightPx * SECONDS_RATIO)
        clockDate.setTextSize(TypedValue.COMPLEX_UNIT_PX, heightPx * DATE_RATIO)

        val iconSize = (heightPx * ICON_RATIO).toInt()
        val iconGap = (heightPx * ICON_GAP_RATIO).toInt()
        for (icon in arrayOf(bluetoothIcon, wifiIcon)) {
            val params = icon.layoutParams as LinearLayout.LayoutParams
            params.width = iconSize
            params.height = iconSize
            icon.layoutParams = params
        }
        val wifiParams = wifiIcon.layoutParams as LinearLayout.LayoutParams
        wifiParams.marginStart = iconGap
        wifiIcon.layoutParams = wifiParams

        val rowParams = clockRow.layoutParams as LinearLayout.LayoutParams
        rowParams.topMargin = (heightPx * CLOCK_MARGIN_RATIO).toInt()
        clockRow.layoutParams = rowParams

        val secondsParams = clockSeconds.layoutParams as LinearLayout.LayoutParams
        val secondsGap = (heightPx * SECONDS_GAP_RATIO).toInt()
        secondsParams.marginStart = secondsGap
        clockSeconds.layoutParams = secondsParams

        // 秒只作为右侧附加信息，不参与居中：把整行右移，使「时:分」正中间与图标行、日期对齐
        clockSeconds.doOnLayout {
            clockRow.translationX = (clockSeconds.width + secondsGap) / 2f
        }

        val dateParams = clockDate.layoutParams as LinearLayout.LayoutParams
        dateParams.topMargin = (heightPx * DATE_MARGIN_RATIO).toInt()
        clockDate.layoutParams = dateParams
    }

    fun setOnTapListener(listener: () -> Unit) {
        rootView.setOnClickListener { listener() }
    }

    fun updateStatus(bluetoothConnected: Boolean, wifiConnected: Boolean) {
        applyState(bluetoothIcon, bluetoothConnected)
        applyState(wifiIcon, wifiConnected)
    }

    /** 已连接纯白，未连接浅灰（alpha 0.35 叠加在纯黑上约等于 #595959） */
    private fun applyState(icon: ImageView, connected: Boolean) {
        icon.alpha = if (connected) connectedAlpha else disconnectedAlpha
    }

    private companion object {
        const val CLOCK_RATIO = 0.233f
        const val SECONDS_RATIO = 0.0808f
        const val SECONDS_GAP_RATIO = 0.014f
        const val DATE_RATIO = 0.048f
        const val ICON_RATIO = 0.088f
        const val ICON_GAP_RATIO = 0.036f
        const val CLOCK_MARGIN_RATIO = 0.055f
        const val DATE_MARGIN_RATIO = 0.058f
    }
}
