package com.minimalist.carlauncher.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.minimalist.carlauncher.R
import com.minimalist.carlauncher.data.LauncherItem

/**
 * ViewPager2 分页适配器：每页固定 2 行 × 3 列六宫格。
 */
class LauncherPagerAdapter(
    private val onClick: (LauncherItem) -> Unit,
    private val onLongClick: (LauncherItem) -> Unit
) : RecyclerView.Adapter<LauncherPagerAdapter.PageHolder>() {

    private var pages: List<List<LauncherItem?>> = listOf(emptyList())

    fun submitPages(newPages: List<List<LauncherItem?>>) {
        pages = newPages.ifEmpty { listOf(emptyList()) }
        notifyDataSetChanged()
    }

    fun pageCount(): Int = pages.size

    override fun getItemCount(): Int = pages.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_launcher_page, parent, false)
        return PageHolder(view, onClick, onLongClick)
    }

    override fun onBindViewHolder(holder: PageHolder, position: Int) {
        holder.bind(pages[position])
    }

    class PageHolder(
        view: View,
        onClick: (LauncherItem) -> Unit,
        onLongClick: (LauncherItem) -> Unit
    ) : RecyclerView.ViewHolder(view) {

        private val gridAdapter = AppGridAdapter(onClick, onLongClick)

        init {
            val gridView = view.findViewById<RecyclerView>(R.id.page_grid)
            gridView.layoutManager = GridLayoutManager(view.context, COLUMN_COUNT)
            gridView.adapter = gridAdapter
            gridView.itemAnimator = null
            gridView.isNestedScrollingEnabled = false
        }

        fun bind(items: List<LauncherItem?>) {
            gridAdapter.submitItems(items)
        }
    }

    private companion object {
        const val COLUMN_COUNT = 3
    }
}
