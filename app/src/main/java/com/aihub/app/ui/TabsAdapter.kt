package com.aihub.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.aihub.app.R
import com.aihub.app.databinding.ItemTabBinding
import com.aihub.app.web.BrowserTab

class TabsAdapter(
    private val tabs: List<BrowserTab>,
    private val activeTabId: Long,
    private val onSelect: (BrowserTab) -> Unit,
    private val onPinToggle: (BrowserTab) -> Unit,
    private val onClose: (BrowserTab) -> Unit
) : RecyclerView.Adapter<TabsAdapter.TabViewHolder>() {

    inner class TabViewHolder(val binding: ItemTabBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TabViewHolder {
        val binding = ItemTabBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TabViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TabViewHolder, position: Int) {
        val tab = tabs[position]
        val ctx = holder.binding.root.context
        val prefix = if (tab.isPinned) "📌 " else ""
        val modeSuffix = if (tab.isDesktopMode) " · ПК" else ""
        holder.binding.tvTabTitle.text = "$prefix${tab.title.ifBlank { tab.url }}$modeSuffix"
        holder.binding.tvTabUrl.text = tab.url

        val isActive = tab.id == activeTabId
        holder.binding.tvTabTitle.setTextColor(
            ContextCompat.getColor(ctx, if (isActive) R.color.accent else R.color.text_primary)
        )
        holder.binding.btnPinTab.alpha = if (tab.isPinned) 1.0f else 0.45f
        holder.binding.btnPinTab.setColorFilter(
            ContextCompat.getColor(ctx, if (tab.isPinned) R.color.accent else R.color.text_secondary)
        )

        holder.binding.tabRow.setOnClickListener { onSelect(tab) }
        holder.binding.btnPinTab.setOnClickListener { onPinToggle(tab) }
        holder.binding.btnCloseTab.setOnClickListener { onClose(tab) }
    }

    override fun getItemCount(): Int = tabs.size
}
