package com.aihub.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.aihub.app.data.PromptTemplate
import com.aihub.app.databinding.ItemPromptBinding

class PromptsAdapter(
    private val prompts: List<PromptTemplate>,
    private val onSelect: (PromptTemplate) -> Unit,
    private val onDelete: (PromptTemplate) -> Unit
) : RecyclerView.Adapter<PromptsAdapter.PromptVH>() {

    inner class PromptVH(val binding: ItemPromptBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PromptVH {
        return PromptVH(ItemPromptBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: PromptVH, position: Int) {
        val item = prompts[position]
        holder.binding.tvPromptTitle.text = item.title
        holder.binding.tvPromptCat.text = item.category
        holder.binding.tvPromptBody.text = item.body.trim()
        holder.binding.btnDeletePrompt.visibility = if (item.builtIn) View.GONE else View.VISIBLE
        holder.binding.promptRow.setOnClickListener { onSelect(item) }
        holder.binding.btnDeletePrompt.setOnClickListener { onDelete(item) }
    }

    override fun getItemCount(): Int = prompts.size
}
