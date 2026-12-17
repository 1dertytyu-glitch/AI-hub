package com.aihub.app.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.aihub.app.chat.FallbackSlot
import com.aihub.app.databinding.ItemFallbackSlotBinding

class FallbackChainAdapter(
    private val slots: MutableList<FallbackSlot>,
    private val onChanged: () -> Unit
) : RecyclerView.Adapter<FallbackChainAdapter.SlotVH>() {

    inner class SlotVH(val binding: ItemFallbackSlotBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SlotVH {
        return SlotVH(ItemFallbackSlotBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: SlotVH, position: Int) {
        val slot = slots[position]
        holder.binding.tvSlotModel.text = "${position + 1}. ${slot.model}"
        holder.binding.tvSlotProvider.text = slot.provider.displayName

        holder.binding.cbSlotEnabled.setOnCheckedChangeListener(null)
        holder.binding.cbSlotEnabled.isChecked = slot.enabled
        holder.binding.cbSlotEnabled.setOnCheckedChangeListener { _, isChecked ->
            slot.enabled = isChecked
            onChanged()
        }

        holder.binding.btnSlotUp.isEnabled = position > 0
        holder.binding.btnSlotUp.alpha = if (position > 0) 1.0f else 0.3f
        holder.binding.btnSlotUp.setOnClickListener {
            val idx = holder.bindingAdapterPosition
            if (idx > 0) {
                val tmp = slots[idx]
                slots[idx] = slots[idx - 1]
                slots[idx - 1] = tmp
                notifyDataSetChanged()
                onChanged()
            }
        }

        holder.binding.btnSlotDown.isEnabled = position < slots.lastIndex
        holder.binding.btnSlotDown.alpha = if (position < slots.lastIndex) 1.0f else 0.3f
        holder.binding.btnSlotDown.setOnClickListener {
            val idx = holder.bindingAdapterPosition
            if (idx in 0 until slots.lastIndex) {
                val tmp = slots[idx]
                slots[idx] = slots[idx + 1]
                slots[idx + 1] = tmp
                notifyDataSetChanged()
                onChanged()
            }
        }

        holder.binding.btnSlotDelete.setOnClickListener {
            val idx = holder.bindingAdapterPosition
            if (idx in slots.indices) {
                slots.removeAt(idx)
                notifyDataSetChanged()
                onChanged()
            }
        }
    }

    override fun getItemCount(): Int = slots.size
}
