package com.minimalist.carlauncher.ui

import android.content.Context
import androidx.appcompat.app.AlertDialog
import com.minimalist.carlauncher.R

/**
 * 长按应用宫格的极简深色操作弹窗：大按钮列表，适配车机触控。
 */
object AppEditDialog {

    enum class EditAction(val titleRes: Int) {
        PIN_TO_FIRST(R.string.edit_pin_to_first),
        MOVE_FORWARD(R.string.edit_move_forward),
        MOVE_BACKWARD(R.string.edit_move_backward),
        REMOVE(R.string.edit_remove)
    }

    fun showEditActions(
        context: Context,
        appLabel: String,
        onTouch: () -> Unit,
        onAction: (EditAction) -> Unit
    ): AlertDialog {
        val actions = EditAction.values()
        val titles = actions.map { context.getString(it.titleRes) }.toTypedArray()
        val dialog = AlertDialog.Builder(context, R.style.Theme_MinimalistCarLauncher_Dialog)
            .setTitle(appLabel)
            .setItems(titles) { dialogInterface, which ->
                dialogInterface.dismiss()
                onAction(actions[which])
            }
            .create()
        dialog.show()
        // 返回 false 不消费事件，弹窗按钮点击不受影响
        dialog.window?.decorView?.setOnTouchListener { _, _ ->
            onTouch()
            false
        }
        return dialog
    }
}
