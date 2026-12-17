package com.aihub.app.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.aihub.app.R
import com.aihub.app.data.AppSettings
import com.aihub.app.databinding.BottomSheetChatSettingsBinding
import com.aihub.app.databinding.BottomSheetChatsListBinding
import com.aihub.app.databinding.ItemChatSessionBinding
import com.aihub.app.databinding.ViewChatBinding
import com.aihub.app.ui.ChatAdapter
import com.aihub.app.ui.FallbackChainAdapter
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatViewController(
    private val context: Context,
    private val binding: ViewChatBinding,
    private val settings: AppSettings,
    private val onOpenPrompts: () -> Unit
) {
    private val engine = ChatFallbackEngine(settings)
    private val sessions = mutableListOf<ChatSession>()
    private val chain = mutableListOf<FallbackSlot>()
    private var activeSession: ChatSession? = null
    private var selectedStartSlotId: String? = null
    private var isGenerating = false
    private lateinit var chatAdapter: ChatAdapter

    fun init() {
        chain.clear()
        chain.addAll(settings.loadFallbackChain())

        sessions.clear()
        sessions.addAll(settings.loadChatSessions())
        val savedActiveId = settings.activeChatId
        activeSession = sessions.firstOrNull { it.id == savedActiveId }
            ?: sessions.firstOrNull()
            ?: createSessionInternal("Новый чат")

        val lm = LinearLayoutManager(context).apply { stackFromEnd = true }
        binding.rvChatMessages.layoutManager = lm
        bindSessionMessages()

        binding.btnChatsList.setOnClickListener { showSessionsSheet() }
        binding.btnNewChat.setOnClickListener {
            if (isGenerating) {
                Toast.makeText(context, "Сначала останови текущий ответ", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            activeSession = createSessionInternal("Новый чат")
            settings.activeChatId = activeSession!!.id
            bindSessionMessages()
            updateHeader()
        }
        binding.btnChatPrompts.setOnClickListener { onOpenPrompts() }
        binding.btnChatSettings.setOnClickListener { showChatSettingsSheet() }
        binding.btnEmptyOpenChatSettings.setOnClickListener { showChatSettingsSheet() }
        binding.tvStartModelChip.setOnClickListener { showStartModelPicker() }
        binding.btnExportChat.setOnClickListener { exportCurrentChat() }

        binding.btnSendChat.setOnClickListener {
            if (isGenerating) {
                engine.cancel()
            } else {
                sendCurrentInput()
            }
        }

        updateHeader()
    }

    fun insertPromptText(text: String) {
        val current = binding.etChatInput.text?.toString().orEmpty()
        val combined = if (current.isBlank()) text else "$current\n$text"
        binding.etChatInput.setText(combined)
        binding.etChatInput.setSelection(combined.length)
        binding.etChatInput.requestFocus()
    }

    fun destroy() {
        engine.shutdown()
    }

    private fun createSessionInternal(title: String): ChatSession {
        val s = ChatSession(id = "chat_${System.currentTimeMillis()}", title = title)
        sessions.add(0, s)
        settings.saveChatSessions(sessions)
        return s
    }

    private fun bindSessionMessages() {
        val msgs = activeSession?.messages ?: mutableListOf()
        chatAdapter = ChatAdapter(
            messages = msgs,
            onCopy = { msg -> copyText(msg.content) },
            onRetryNextModel = { msg -> retryAfterMessage(msg) }
        )
        binding.rvChatMessages.adapter = chatAdapter
        refreshEmptyState()
        if (msgs.isNotEmpty()) {
            binding.rvChatMessages.scrollToPosition(msgs.lastIndex)
        }
    }

    private fun refreshEmptyState() {
        val hasMsgs = (activeSession?.messages?.isNotEmpty() == true)
        binding.chatEmptyView.visibility = if (hasMsgs) View.GONE else View.VISIBLE
        binding.rvChatMessages.visibility = if (hasMsgs) View.VISIBLE else View.GONE
    }

    private fun updateHeader() {
        binding.tvChatTitle.text = activeSession?.title ?: context.getString(R.string.chat_title)
        val enabledSlots = chain.filter { it.enabled }
        binding.tvChainStatus.text = if (enabledSlots.isEmpty()) {
            "Нет активных моделей — нажми ⚙"
        } else {
            "Цепочка: ${enabledSlots.size} мод. · Fallback вкл."
        }

        val startSlot = enabledSlots.firstOrNull { it.id == selectedStartSlotId }
        binding.tvStartModelChip.text = when {
            enabledSlots.isEmpty() -> "⚙ Подключи API-ключ для чата"
            startSlot != null -> "Старт: ${startSlot.provider.displayName} · ${startSlot.model}"
            else -> "Авто (${enabledSlots.first().model}) · ↓ сменить"
        }
    }

    private fun sendCurrentInput() {
        val text = binding.etChatInput.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return

        val enabled = buildOrderedSlots(selectedStartSlotId)
        if (enabled.isEmpty()) {
            Toast.makeText(context, "Сначала добавь API-ключ и модели в ⚙", Toast.LENGTH_LONG).show()
            showChatSettingsSheet()
            return
        }

        val session = activeSession ?: createSessionInternal("Новый чат").also { activeSession = it }
        if (session.messages.none { it.role == "user" }) {
            session.title = text.take(40)
        }
        val userMsg = ChatMessage(id = "u_${System.currentTimeMillis()}", role = "user", content = text)
        appendMessage(session, userMsg)
        binding.etChatInput.setText("")
        updateHeader()
        dispatchToEngine(session, enabled)
    }

    private fun retryAfterMessage(assistantMsg: ChatMessage) {
        if (isGenerating) {
            Toast.makeText(context, "Дождись или останови текущий ответ", Toast.LENGTH_SHORT).show()
            return
        }
        val session = activeSession ?: return
        val enabled = chain.filter { it.enabled }
        if (enabled.size < 2) {
            Toast.makeText(context, "Для переключения нужно минимум 2 модели в цепочке", Toast.LENGTH_SHORT).show()
            return
        }
        val currentIdx = enabled.indexOfFirst { it.model == assistantMsg.modelId }
        val nextSlot = if (currentIdx >= 0) enabled[(currentIdx + 1) % enabled.size] else enabled.first()
        val ordered = buildOrderedSlots(nextSlot.id)

        // Remove the old assistant reply if it's the last assistant message, so context stays clean
        val pos = session.messages.indexOfFirst { it.id == assistantMsg.id }
        if (pos >= 0 && pos == session.messages.lastIndex) {
            session.messages.removeAt(pos)
            chatAdapter.notifyItemRemoved(pos)
        }
        appendMessage(
            session,
            ChatMessage(
                id = "n_${System.currentTimeMillis()}",
                role = "notice",
                content = "↻ Повтор запроса на ${nextSlot.label}"
            )
        )
        dispatchToEngine(session, ordered)
    }

    private fun buildOrderedSlots(startId: String?): List<FallbackSlot> {
        val enabled = chain.filter { it.enabled }
        if (startId == null || enabled.isEmpty()) return enabled
        val idx = enabled.indexOfFirst { it.id == startId }
        if (idx <= 0) return enabled
        return enabled.subList(idx, enabled.size) + enabled.subList(0, idx)
    }

    private fun dispatchToEngine(session: ChatSession, orderedSlots: List<FallbackSlot>) {
        setGeneratingUi(true, "Запрос → ${orderedSlots.first().model}...")
        engine.sendWithFallback(
            history = session.messages.toList(),
            orderedSlots = orderedSlots,
            systemPrompt = settings.chatSystemPrompt,
            callback = object : ChatFallbackEngine.Callback {
                override fun onAttempting(slot: FallbackSlot, attemptIndex: Int, total: Int) {
                    binding.tvChatProgressText.text = "[$attemptIndex/$total] ${slot.provider.displayName}: ${slot.model}..."
                }

                override fun onFallbackSwitch(fromSlot: FallbackSlot, toSlot: FallbackSlot, reason: String) {
                    if (settings.warnOnFallback) {
                        appendMessage(
                            session,
                            ChatMessage(
                                id = "n_${System.nanoTime()}",
                                role = "notice",
                                content = "⚠ ${fromSlot.label} недоступна ($reason).\nДиалог продолжает ${toSlot.label} с сохранением всей истории."
                            )
                        )
                    }
                }

                override fun onSuccess(slot: FallbackSlot, text: String, latencyMs: Long) {
                    appendMessage(
                        session,
                        ChatMessage(
                            id = "a_${System.currentTimeMillis()}",
                            role = "assistant",
                            content = text,
                            providerLabel = slot.provider.displayName,
                            modelId = slot.model,
                            latencyMs = latencyMs
                        )
                    )
                    setGeneratingUi(false, "")
                }

                override fun onAllFailed(errorsSummary: String) {
                    appendMessage(
                        session,
                        ChatMessage(
                            id = "err_${System.currentTimeMillis()}",
                            role = "notice",
                            content = "Ни одна модель не ответила:\n$errorsSummary"
                        )
                    )
                    setGeneratingUi(false, "")
                }

                override fun onCancelled() {
                    appendMessage(
                        session,
                        ChatMessage(
                            id = "c_${System.currentTimeMillis()}",
                            role = "notice",
                            content = "Запрос остановлен пользователем."
                        )
                    )
                    setGeneratingUi(false, "")
                }
            }
        )
    }

    private fun appendMessage(session: ChatSession, msg: ChatMessage) {
        session.messages.add(msg)
        session.updatedAt = System.currentTimeMillis()
        // Move active session to top
        val idx = sessions.indexOfFirst { it.id == session.id }
        if (idx > 0) {
            sessions.removeAt(idx)
            sessions.add(0, session)
        }
        settings.saveChatSessions(sessions)
        settings.activeChatId = session.id
        if (activeSession?.id == session.id) {
            refreshEmptyState()
            val pos = session.messages.lastIndex
            chatAdapter.notifyItemInserted(pos)
            binding.rvChatMessages.scrollToPosition(pos)
        }
    }

    private fun setGeneratingUi(generating: Boolean, statusText: String) {
        isGenerating = generating
        binding.chatProgressStrip.visibility = if (generating) View.VISIBLE else View.GONE
        binding.tvChatProgressText.text = statusText
        binding.btnSendChat.setImageResource(if (generating) R.drawable.ic_stop else R.drawable.ic_send)
        binding.btnSendChat.contentDescription = context.getString(
            if (generating) R.string.cd_stop else R.string.cd_send
        )
    }

    private fun showStartModelPicker() {
        val enabled = chain.filter { it.enabled }
        if (enabled.isEmpty()) {
            showChatSettingsSheet()
            return
        }
        val labels = (listOf("Авто (первая в цепочке)") + enabled.map { it.label }).toTypedArray()
        val currentIdx = selectedStartSlotId?.let { id -> enabled.indexOfFirst { it.id == id } + 1 } ?: 0
        AlertDialog.Builder(context)
            .setTitle("С какой модели начинать")
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                selectedStartSlotId = if (which == 0) null else enabled[which - 1].id
                updateHeader()
                dialog.dismiss()
            }
            .setNegativeButton("Настроить цепочку") { _, _ -> showChatSettingsSheet() }
            .show()
    }

    private fun showSessionsSheet() {
        val dialog = BottomSheetDialog(context)
        val sheet = BottomSheetChatsListBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(sheet.root)
        sheet.rvSessions.layoutManager = LinearLayoutManager(context)

        val fmt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())

        fun refresh() {
            sheet.rvSessions.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                    val b = ItemChatSessionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
                    return object : RecyclerView.ViewHolder(b.root) { val binding = b }
                }

                override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                    val s = sessions[position]
                    val b = ItemChatSessionBinding.bind(holder.itemView)
                    b.tvSessionTitle.text = s.title
                    val msgCount = s.messages.count { it.role == "user" || it.role == "assistant" }
                    b.tvSessionMeta.text = "$msgCount сообщ. · ${fmt.format(Date(s.updatedAt))}"
                    b.sessionRow.setOnClickListener {
                        if (isGenerating) return@setOnClickListener
                        activeSession = s
                        settings.activeChatId = s.id
                        bindSessionMessages()
                        updateHeader()
                        dialog.dismiss()
                    }
                    b.btnDeleteSession.setOnClickListener {
                        if (isGenerating) return@setOnClickListener
                        val idx = holder.bindingAdapterPosition
                        if (idx in sessions.indices) {
                            val removed = sessions.removeAt(idx)
                            if (activeSession?.id == removed.id) {
                                activeSession = sessions.firstOrNull() ?: createSessionInternal("Новый чат")
                                settings.activeChatId = activeSession!!.id
                                bindSessionMessages()
                                updateHeader()
                            }
                            settings.saveChatSessions(sessions)
                            refresh()
                        }
                    }
                }

                override fun getItemCount(): Int = sessions.size
            }
        }

        sheet.btnCreateSession.setOnClickListener {
            if (isGenerating) return@setOnClickListener
            activeSession = createSessionInternal("Новый чат")
            settings.activeChatId = activeSession!!.id
            bindSessionMessages()
            updateHeader()
            dialog.dismiss()
        }

        refresh()
        dialog.show()
    }

    fun showChatSettingsSheet() {
        val dialog = BottomSheetDialog(context)
        val sheet = BottomSheetChatSettingsBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(sheet.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true

        sheet.etKeyOpenRouter.setText(settings.getApiKey(ProviderType.OPENROUTER))
        sheet.etKeyGroq.setText(settings.getApiKey(ProviderType.GROQ))
        sheet.etKeyGemini.setText(settings.getApiKey(ProviderType.GEMINI))
        sheet.etCustomBaseUrl.setText(settings.customBaseUrl)
        sheet.etKeyCustom.setText(settings.getApiKey(ProviderType.CUSTOM))
        sheet.etSystemPrompt.setText(settings.chatSystemPrompt)
        sheet.cbWarnOnFallback.isChecked = settings.warnOnFallback

        sheet.rvFallbackChain.layoutManager = LinearLayoutManager(context)
        val chainAdapter = FallbackChainAdapter(chain) {
            settings.saveFallbackChain(chain)
            updateHeader()
        }
        sheet.rvFallbackChain.adapter = chainAdapter

        fun persistFields() {
            settings.setApiKey(ProviderType.OPENROUTER, sheet.etKeyOpenRouter.text.toString())
            settings.setApiKey(ProviderType.GROQ, sheet.etKeyGroq.text.toString())
            settings.setApiKey(ProviderType.GEMINI, sheet.etKeyGemini.text.toString())
            settings.customBaseUrl = sheet.etCustomBaseUrl.text.toString()
            settings.setApiKey(ProviderType.CUSTOM, sheet.etKeyCustom.text.toString())
            settings.chatSystemPrompt = sheet.etSystemPrompt.text.toString()
            settings.warnOnFallback = sheet.cbWarnOnFallback.isChecked
        }

        sheet.btnSaveChatKeys.setOnClickListener {
            persistFields()
            settings.saveFallbackChain(chain)
            updateHeader()
            Toast.makeText(context, "Ключи и настройки сохранены", Toast.LENGTH_SHORT).show()
        }

        sheet.btnFetchModels.setOnClickListener {
            persistFields()
            sheet.btnFetchModels.isEnabled = false
            sheet.tvFetchStatus.text = "Проверяю ключи и запрашиваю актуальные модели..."
            engine.fetchAvailableModels { res ->
                sheet.btnFetchModels.isEnabled = true
                sheet.tvFetchStatus.text = res.report
                if (res.slots.isNotEmpty()) {
                    val existingKeys = chain.map { "${it.provider.name}:${it.model}" }.toSet()
                    var added = 0
                    res.slots.forEach { s ->
                        val k = "${s.provider.name}:${s.model}"
                        if (k !in existingKeys) {
                            chain.add(s)
                            added++
                        }
                    }
                    settings.saveFallbackChain(chain)
                    chainAdapter.notifyDataSetChanged()
                    updateHeader()
                    Toast.makeText(context, "Добавлено моделей в цепочку: $added", Toast.LENGTH_SHORT).show()
                }
            }
        }

        sheet.btnAddSlotManual.setOnClickListener {
            persistFields()
            showAddSlotDialog { newSlot ->
                chain.add(newSlot)
                settings.saveFallbackChain(chain)
                chainAdapter.notifyDataSetChanged()
                updateHeader()
            }
        }

        dialog.setOnDismissListener {
            persistFields()
            settings.saveFallbackChain(chain)
            updateHeader()
        }

        dialog.show()
    }

    private fun showAddSlotDialog(onAdd: (FallbackSlot) -> Unit) {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val spinner = Spinner(context)
        val providers = ProviderType.values()
        spinner.adapter = ArrayAdapter(
            context,
            android.R.layout.simple_spinner_dropdown_item,
            providers.map { it.displayName }
        )
        val etModel = EditText(context).apply {
            hint = "ID модели (напр. из списка API провайдера)"
            setSingleLine(true)
        }
        box.addView(spinner)
        box.addView(etModel)

        AlertDialog.Builder(context)
            .setTitle("Добавить модель в цепочку")
            .setView(box)
            .setPositiveButton("Добавить") { _, _ ->
                val modelId = etModel.text.toString().trim()
                if (modelId.isNotEmpty()) {
                    val provider = providers[spinner.selectedItemPosition]
                    onAdd(FallbackSlot("m_${System.currentTimeMillis()}", provider, modelId, true))
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun exportCurrentChat() {
        val session = activeSession ?: return
        if (session.messages.isEmpty()) {
            Toast.makeText(context, "Чат пуст", Toast.LENGTH_SHORT).show()
            return
        }
        val md = buildString {
            append("# ").append(session.title).append("\n\n")
            session.messages.forEach { m ->
                when (m.role) {
                    "user" -> append("**Вы:**\n").append(m.content).append("\n\n")
                    "assistant" -> append("**${m.providerLabel} · ${m.modelId}:**\n").append(m.content).append("\n\n")
                    else -> append("> ").append(m.content.replace("\n", " ")).append("\n\n")
                }
            }
        }
        runCatching {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, session.title)
                putExtra(Intent.EXTRA_TEXT, md)
            }
            context.startActivity(Intent.createChooser(share, "Экспорт чата (Markdown)"))
        }.onFailure {
            copyText(md)
        }
    }

    private fun copyText(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("AI Hub Chat", text))
        Toast.makeText(context, "Скопировано", Toast.LENGTH_SHORT).show()
    }
}
