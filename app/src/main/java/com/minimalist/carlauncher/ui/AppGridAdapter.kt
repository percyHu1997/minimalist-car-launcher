package com.minimalist.carlauncher.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.minimalist.carlauncher.R
import com.minimalist.carlauncher.data.LauncherItem
import com.minimalist.carlauncher.data.LauncherItem.AppEntryItem

/**
 * 单页 6 格宫格适配器。空位用 INVISIBLE 占位，保证翻页时宫格位置稳定。
 */
class AppGridAdapter(
    private val onClick: (LauncherItem) -> Unit,
    private val onLongClick: (LauncherItem) -> Unit
) : RecyclerView.Adapter<AppGridAdapter.TileViewHolder>() {

    private var items: List<LauncherItem?> = emptyList()
    private var tileHeight: Int = 0

    fun submitItems(newItems: List<LauncherItem?>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TileViewHolder {
        if (tileHeight == 0) {
            // 宫格高度按屏幕高度比例固定，低配车机上避免每帧重新测量
            val screenHeight = parent.context.resources.displayMetrics.heightPixels
            tileHeight = (screenHeight * TILE_HEIGHT_RATIO).toInt()
        }
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app_tile, parent, false)
        return TileViewHolder(view)
    }

    override fun onBindViewHolder(holder: TileViewHolder, position: Int) {
        val item = items.getOrNull(position)
        holder.bind(item)
        val layoutParams = holder.itemView.layoutParams
        if (layoutParams.height != tileHeight) {
            layoutParams.height = tileHeight
            holder.itemView.layoutParams = layoutParams
        }
        holder.itemView.setOnClickListener {
            item?.let(onClick)
        }
        holder.itemView.setOnLongClickListener {
            if (item != null) {
                onLongClick(item)
                true
            } else {
                false
            }
        }
    }

    class TileViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        private val iconView: ImageView = view.findViewById(R.id.tile_icon)
        private val labelView: TextView = view.findViewById(R.id.tile_label)

        fun bind(item: LauncherItem?) {
            if (item == null) {
                itemView.visibility = View.INVISIBLE
                itemView.isClickable = false
                itemView.isLongClickable = false
                return
            }
            itemView.visibility = View.VISIBLE
            itemView.isClickable = true
            itemView.isLongClickable = true
            when (item) {
                is LauncherItem.LockActionItem -> {
                    iconView.setImageResource(R.drawable.ic_lock)
                    labelView.text = itemView.context.getString(R.string.lock_action)
                }
                is LauncherItem.AllAppsItem -> {
                    iconView.setImageResource(R.drawable.ic_all_apps)
                    labelView.text = itemView.context.getString(R.string.all_apps)
                }
                is LauncherItem.AddAppItem -> {
                    iconView.setImageResource(R.drawable.ic_add)
                    labelView.text = itemView.context.getString(R.string.add_app)
                }
                is AppEntryItem -> {
                    iconView.setImageDrawable(item.icon)
                    labelView.text = item.label
                }
            }
        }
    }

    private companion object {
        const val TILE_HEIGHT_RATIO = 0.30f
    }
}
