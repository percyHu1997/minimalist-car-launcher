package com.minimalist.carlauncher.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatDialog
import com.minimalist.carlauncher.R
import com.minimalist.carlauncher.data.LauncherItem.AppEntryItem

/**
 * 深色应用列表弹窗，按屏幕比例限制高度，避免在 1024×600 车机屏上溢出。
 * - [Mode.LAUNCH]：点击任意一行直接打开应用（「全部应用」）
 * - [Mode.MANAGE]：勾选管理桌面上显示的应用（「添加」）
 */
object AppListDialog {

    enum class Mode { LAUNCH, MANAGE }

    fun show(
        context: Context,
        title: String,
        apps: List<AppEntryItem>,
        mode: Mode,
        selected: Set<String>,
        onTouch: () -> Unit,
        onItemClick: (AppEntryItem) -> Unit = {},
        onConfirm: (Set<String>) -> Unit = {}
    ): AppCompatDialog {
        val dialog = AppCompatDialog(context, R.style.Theme_MinimalistCarLauncher_Dialog)
        dialog.setContentView(R.layout.dialog_app_list)

        val titleView = dialog.findViewById<TextView>(R.id.dialog_title)!!
        val listView = dialog.findViewById<ListView>(R.id.dialog_list)!!
        val buttonRow = dialog.findViewById<LinearLayout>(R.id.dialog_buttons)!!
        val cancelView = dialog.findViewById<TextView>(R.id.dialog_cancel)!!
        val confirmView = dialog.findViewById<TextView>(R.id.dialog_confirm)!!

        titleView.text = title
        buttonRow.visibility = if (mode == Mode.MANAGE) View.VISIBLE else View.GONE

        val checked = selected.toMutableSet()
        val adapter = AppListAdapter(apps, mode, checked) { app ->
            if (mode == Mode.LAUNCH) {
                dialog.dismiss()
                onItemClick(app)
            } else {
                if (checked.contains(app.componentName)) {
                    checked.remove(app.componentName)
                } else {
                    checked.add(app.componentName)
                }
                onTouch()
            }
        }
        listView.adapter = adapter

        cancelView.setOnClickListener { dialog.dismiss() }
        confirmView.setOnClickListener {
            dialog.dismiss()
            onConfirm(checked.toSet())
        }

        dialog.setOnShowListener {
            val width = (context.resources.displayMetrics.widthPixels * WIDTH_RATIO).toInt()
            val height = (context.resources.displayMetrics.heightPixels * HEIGHT_RATIO).toInt()
            dialog.window?.setLayout(width, height)
        }
        dialog.show()
        // 返回 false 不消费事件，列表点击不受影响，仅用于重置 30 秒无操作计时
        dialog.window?.decorView?.setOnTouchListener { _, _ ->
            onTouch()
            false
        }
        return dialog
    }

    private class AppListAdapter(
        private val apps: List<AppEntryItem>,
        private val mode: Mode,
        private val checked: MutableSet<String>,
        private val onRowClick: (AppEntryItem) -> Unit
    ) : BaseAdapter() {

        override fun getCount(): Int = apps.size

        override fun getItem(position: Int): AppEntryItem = apps[position]

        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(parent.context)
                .inflate(R.layout.item_dialog_app, parent, false)
            val app = apps[position]
            view.findViewById<ImageView>(R.id.item_icon).setImageDrawable(app.icon)
            view.findViewById<TextView>(R.id.item_label).text = app.label
            val checkView = view.findViewById<ImageView>(R.id.item_check)
            val isChecked = mode == Mode.MANAGE && checked.contains(app.componentName)
            checkView.visibility = if (isChecked) View.VISIBLE else View.GONE
            // 选中态：高亮底色 + 勾选图标；未选中保持透明
            view.setBackgroundColor(if (isChecked) SELECTED_BACKGROUND else 0x00000000)
            view.findViewById<TextView>(R.id.item_label).setTextColor(
                if (mode == Mode.MANAGE && !isChecked) 0xFFCCCCCC.toInt() else 0xFFFFFFFF.toInt()
            )
            view.setOnClickListener {
                onRowClick(app)
                if (mode == Mode.MANAGE) notifyDataSetChanged()
            }
            return view
        }
    }

    private const val WIDTH_RATIO = 0.6f
    private const val HEIGHT_RATIO = 0.82f
    private const val SELECTED_BACKGROUND = 0x1FFFFFFF
}
