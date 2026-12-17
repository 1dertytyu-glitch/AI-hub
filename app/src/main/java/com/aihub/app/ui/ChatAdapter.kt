package com.aihub.app.ui

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.aihub.app.R
import com.aihub.app.chat.ChatMessage
import com.aihub.app.databinding.ItemChatAssistantBinding
import com.aihub.app.databinding.ItemChatSystemBinding
import com.aihub.app.databinding.ItemChatUserBinding

class ChatAdapter(
    private val messages: List<ChatMessage>,
    private val onCopy: (ChatMessage) -> Unit,
    private val onRetryNextModel: (ChatMessage) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    override fun getItemViewType(position: Int): Int = when (messages[position].role) {
        "user" -> TYPE_USER
        "notice" -> TYPE_NOTICE
        else -> TYPE_ASSISTANT
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_USER -> UserVH(ItemChatUserBinding.inflate(inflater, parent, false))
            TYPE_NOTICE -> NoticeVH(ItemChatSystemBinding.inflate(inflater, parent, false))
            else -> AssistantVH(ItemChatAssistantBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val msg = messages[position]
        when (holder) {
            is UserVH -> holder.binding.tvMsgBody.text = msg.content
            is NoticeVH -> holder.binding.tvNoticeText.text = msg.content
            is AssistantVH -> {
                val ctx = holder.binding.root.context
                val codeBg = ContextCompat.getColor(ctx, R.color.bg_elevated)
                val sec = if (msg.latencyMs > 0L) " · ${String.format("%.1f", msg.latencyMs / 1000.0)} с" else ""
                val meta = if (msg.providerLabel.isNotBlank()) {
                    "${msg.providerLabel} · ${msg.modelId}$sec"
                } else {
                    "ИИ-ответ$sec"
                }
                holder.binding.tvMsgMeta.text = meta
                holder.binding.tvMsgBody.text = formatMarkdownLite(msg.content, codeBg)
                holder.binding.btnCopyMsg.setOnClickListener { onCopy(msg) }
                holder.binding.btnRetryNextModel.setOnClickListener { onRetryNextModel(msg) }
            }
        }
    }

    override fun getItemCount(): Int = messages.size

    private class UserVH(val binding: ItemChatUserBinding) : RecyclerView.ViewHolder(binding.root)
    private class NoticeVH(val binding: ItemChatSystemBinding) : RecyclerView.ViewHolder(binding.root)
    private class AssistantVH(val binding: ItemChatAssistantBinding) : RecyclerView.ViewHolder(binding.root)

    private fun formatMarkdownLite(raw: String, codeBg: Int): CharSequence {
        val out = SpannableStringBuilder()
        val lines = raw.split('\n')
        var inCodeBlock = false

        for ((index, line) in lines.withIndex()) {
            if (line.trimStart().startsWith("```")) {
                inCodeBlock = !inCodeBlock
                if (inCodeBlock) {
                    val lang = line.trimStart().removePrefix("```").trim()
                    if (lang.isNotEmpty()) {
                        val s = out.length
                        out.append("[$lang]\n")
                        out.setSpan(RelativeSizeSpan(0.82f), s, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        out.setSpan(StyleSpan(Typeface.BOLD), s, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
                continue
            }

            val lineStart = out.length
            if (inCodeBlock) {
                out.append(line)
                out.setSpan(TypefaceSpan("monospace"), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                out.setSpan(BackgroundColorSpan(codeBg), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                out.setSpan(RelativeSizeSpan(0.9f), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else {
                val trimmed = line.trimStart()
                when {
                    trimmed.startsWith("### ") -> {
                        appendInlineFormatted(out, trimmed.removePrefix("### "), codeBg)
                        out.setSpan(StyleSpan(Typeface.BOLD), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        out.setSpan(RelativeSizeSpan(1.06f), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    trimmed.startsWith("## ") -> {
                        appendInlineFormatted(out, trimmed.removePrefix("## "), codeBg)
                        out.setSpan(StyleSpan(Typeface.BOLD), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        out.setSpan(RelativeSizeSpan(1.12f), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    trimmed.startsWith("# ") -> {
                        appendInlineFormatted(out, trimmed.removePrefix("# "), codeBg)
                        out.setSpan(StyleSpan(Typeface.BOLD), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        out.setSpan(RelativeSizeSpan(1.18f), lineStart, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                        out.append("• ")
                        appendInlineFormatted(out, trimmed.substring(2), codeBg)
                    }
                    else -> appendInlineFormatted(out, line, codeBg)
                }
            }

            if (index < lines.lastIndex) {
                out.append('\n')
            }
        }
        return out
    }

    private fun appendInlineFormatted(out: SpannableStringBuilder, text: String, codeBg: Int) {
        var i = 0
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end > i + 2) {
                    val s = out.length
                    out.append(text.substring(i + 2, end))
                    out.setSpan(StyleSpan(Typeface.BOLD), s, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = end + 2
                    continue
                }
            }
            if (text[i] == '`') {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    val s = out.length
                    out.append(text.substring(i + 1, end))
                    out.setSpan(TypefaceSpan("monospace"), s, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    out.setSpan(BackgroundColorSpan(codeBg), s, out.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = end + 1
                    continue
                }
            }
            out.append(text[i])
            i++
        }
    }

    companion object {
        private const val TYPE_USER = 1
        private const val TYPE_ASSISTANT = 2
        private const val TYPE_NOTICE = 3
    }
}
