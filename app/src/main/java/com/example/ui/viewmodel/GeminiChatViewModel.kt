package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ProxyEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "GeminiChatViewModel"
private const val AI_TIMEOUT_MS = 60_000L

sealed interface ChatUiState {
    data object Idle : ChatUiState
    data object Loading : ChatUiState
    data class Streaming(val text: String) : ChatUiState
    data class Success(val text: String) : ChatUiState
    data class Error(val message: String) : ChatUiState
}

enum class ChatRole {
    USER,
    ASSISTANT
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val text: String,
    val isStreaming: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

class GeminiChatViewModel : ViewModel() {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    You are an expert network engineering and proxy infrastructure assistant embedded inside the Proxy Hunter mobile/desktop app.
                    Help users understand HTTP, SOCKS4, and SOCKS5 proxies, anonymity levels (Transparent, Anonymous, Elite), latency optimization, quality scoring (0-100 based on response speed and connection stability), whitelist pinning, auto-pruning thresholds, and multi-threaded Python aiohttp testing workflows.
                    When live proxy pool telemetry is attached to a message, analyze the actual numbers and nodes provided accurately without inventing proxies.
                    Keep answers clear, practical, and concise.
                    """.trimIndent()
                )
            }
        )
    }

    private var chatSession: Chat? = null
    private var activeStreamJob: Job? = null
    private var lastSubmittedPrompt: String? = null
    private var lastPoolSummary: String? = null

    private val _uiState = MutableStateFlow<ChatUiState>(ChatUiState.Idle)
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _includePoolContext = MutableStateFlow(true)
    val includePoolContext: StateFlow<Boolean> = _includePoolContext.asStateFlow()

    fun togglePoolContext() {
        _includePoolContext.value = !_includePoolContext.value
    }

    private fun getOrCreateChat(): Chat {
        return chatSession ?: model.startChat().also { chatSession = it }
    }

    fun sendMessage(
        rawPrompt: String,
        allProxies: List<ProxyEntity>,
        workingProxies: List<ProxyEntity>,
        pinnedProxies: List<ProxyEntity>,
        appliedDeviceProxy: Pair<ProxyEntity, String>?
    ) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty()) return

        activeStreamJob?.cancel()

        val poolSummary = if (_includePoolContext.value) {
            buildPoolSummary(allProxies, workingProxies, pinnedProxies, appliedDeviceProxy)
        } else {
            null
        }
        lastSubmittedPrompt = trimmed
        lastPoolSummary = poolSummary

        val userMessage = ChatMessage(
            role = ChatRole.USER,
            text = trimmed
        )
        val assistantId = UUID.randomUUID().toString()
        val assistantPlaceholder = ChatMessage(
            id = assistantId,
            role = ChatRole.ASSISTANT,
            text = "",
            isStreaming = true
        )

        _messages.value = _messages.value + userMessage + assistantPlaceholder
        _uiState.value = ChatUiState.Loading

        val payloadPrompt = if (poolSummary != null) {
            """
            [Live App Proxy Telemetry]
            $poolSummary

            [User Question]
            $trimmed
            """.trimIndent()
        } else {
            trimmed
        }

        launchStreamRequest(assistantId = assistantId, promptPayload = payloadPrompt)
    }

    fun retryLastMessage() {
        val prompt = lastSubmittedPrompt ?: return
        val assistantId = UUID.randomUUID().toString()
        val assistantPlaceholder = ChatMessage(
            id = assistantId,
            role = ChatRole.ASSISTANT,
            text = "",
            isStreaming = true
        )
        _messages.value = _messages.value + assistantPlaceholder
        _uiState.value = ChatUiState.Loading

        val payloadPrompt = lastPoolSummary?.let { summary ->
            """
            [Live App Proxy Telemetry]
            $summary

            [User Question]
            $prompt
            """.trimIndent()
        } ?: prompt

        launchStreamRequest(assistantId = assistantId, promptPayload = payloadPrompt)
    }

    private fun launchStreamRequest(assistantId: String, promptPayload: String) {
        activeStreamJob = viewModelScope.launch {
            val accumulated = StringBuilder()
            try {
                val chat = getOrCreateChat()
                withTimeout(AI_TIMEOUT_MS) {
                    chat.sendMessageStream(promptPayload).collect { chunk ->
                        val chunkText = chunk.text.orEmpty()
                        if (chunkText.isNotEmpty()) {
                            accumulated.append(chunkText)
                            val currentText = accumulated.toString()
                            updateAssistantMessage(
                                id = assistantId,
                                text = currentText,
                                isStreaming = true
                            )
                            _uiState.value = ChatUiState.Streaming(currentText)
                        }
                    }
                }

                val finalText = accumulated.toString()
                if (finalText.isNotBlank()) {
                    updateAssistantMessage(
                        id = assistantId,
                        text = finalText,
                        isStreaming = false
                    )
                    _uiState.value = ChatUiState.Success(finalText)
                } else {
                    removeMessage(assistantId)
                    _uiState.value = ChatUiState.Error("Gemini returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini chat request timed out after ${AI_TIMEOUT_MS / 1000}s", e)
                finalizePartialOrRemove(assistantId, accumulated.toString())
                _uiState.value = ChatUiState.Error(
                    "Request timed out after 60 seconds. Check your connection and try again."
                )
            } catch (e: CancellationException) {
                finalizePartialOrRemove(assistantId, accumulated.toString())
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI chat inference failed", e)
                finalizePartialOrRemove(assistantId, accumulated.toString())
                _uiState.value = ChatUiState.Error(
                    e.localizedMessage ?: "Failed to reach Gemini AI. Check App Check & network settings."
                )
            }
        }
    }

    fun stopGeneration() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        val updated = _messages.value.mapNotNull { msg ->
            if (msg.isStreaming) {
                if (msg.text.isBlank()) null else msg.copy(isStreaming = false)
            } else {
                msg
            }
        }
        _messages.value = updated
        _uiState.value = ChatUiState.Idle
    }

    fun dismissError() {
        if (_uiState.value is ChatUiState.Error) {
            _uiState.value = ChatUiState.Idle
        }
    }

    fun clearChat() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        chatSession = null
        lastSubmittedPrompt = null
        lastPoolSummary = null
        _messages.value = emptyList()
        _uiState.value = ChatUiState.Idle
    }

    private fun updateAssistantMessage(id: String, text: String, isStreaming: Boolean) {
        _messages.value = _messages.value.map { msg ->
            if (msg.id == id) msg.copy(text = text, isStreaming = isStreaming) else msg
        }
    }

    private fun removeMessage(id: String) {
        _messages.value = _messages.value.filterNot { it.id == id }
    }

    private fun finalizePartialOrRemove(id: String, accumulated: String) {
        if (accumulated.isBlank()) {
            removeMessage(id)
        } else {
            updateAssistantMessage(id = id, text = accumulated, isStreaming = false)
        }
    }

    private fun buildPoolSummary(
        allProxies: List<ProxyEntity>,
        workingProxies: List<ProxyEntity>,
        pinnedProxies: List<ProxyEntity>,
        appliedDeviceProxy: Pair<ProxyEntity, String>?
    ): String {
        val checked = allProxies.count { it.isChecked }
        val httpCount = workingProxies.count { it.protocol.equals("HTTP", ignoreCase = true) }
        val socks4Count = workingProxies.count { it.protocol.equals("SOCKS4", ignoreCase = true) }
        val socks5Count = workingProxies.count { it.protocol.equals("SOCKS5", ignoreCase = true) }
        val avgQuality = if (workingProxies.isNotEmpty()) {
            workingProxies.map { it.qualityScore }.average().toInt()
        } else {
            0
        }
        val avgLatency = workingProxies.filter { it.latency > 0 }.let { timed ->
            if (timed.isNotEmpty()) timed.map { it.latency }.average().toInt() else -1
        }
        val topNodes = workingProxies
            .sortedWith(compareByDescending<ProxyEntity> { it.qualityScore }.thenBy { it.latency })
            .take(5)
            .joinToString("; ") {
                "${it.ip}:${it.port} (${it.protocol}, ${it.anonymity}, ${it.country}, ${it.latency}ms, score=${it.qualityScore}/100, pinned=${it.isPinned})"
            }
            .ifBlank { "None tested yet" }

        val activeDeviceStr = appliedDeviceProxy?.let { (proxy, proto) ->
            "${proxy.ip}:${proxy.port} via $proto (score=${proxy.qualityScore})"
        } ?: "Direct connection (none applied)"

        return buildString {
            appendLine("Total stored proxies: ${allProxies.size} (checked: $checked, working: ${workingProxies.size}, whitelisted/pinned: ${pinnedProxies.size})")
            appendLine("Working by protocol -> HTTP: $httpCount, SOCKS4: $socks4Count, SOCKS5: $socks5Count")
            appendLine("Average working quality score: $avgQuality/100 | Average latency: ${if (avgLatency >= 0) "${avgLatency}ms" else "N/A"}")
            appendLine("Active device proxy: $activeDeviceStr")
            append("Top working proxies: $topNodes")
        }
    }
}
