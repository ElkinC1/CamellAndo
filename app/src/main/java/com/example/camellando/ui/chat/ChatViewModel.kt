package com.example.camellando.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ChatRepository
import com.example.camellando.data.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

data class ChatMessageItem(
    val id: String,
    val senderId: String,
    val text: String,
    val timestamp: String,
    val isFromMe: Boolean
)

data class ChatPreviewItem(
    val id: String,
    val otherUserId: String,
    val providerName: String,
    val profession: String,
    val lastMessage: String,
    val time: String,
    val unreadCount: Int = 0
)

data class ChatUiState(
    val isLoading: Boolean = true,
    val currentUserId: String? = null,
    val chats: List<ChatPreviewItem> = emptyList(),
    val selectedChatId: String? = null,
    val activeMessages: List<ChatMessageItem> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null

    init {
        cargarChats()
    }

    fun cargarChats() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val userId = authRepository.getCurrentUserId().getOrNull()
                    ?: return@withContext Result.failure<Pair<String, List<ChatPreviewItem>>>(
                        IllegalStateException("Inicia sesión para ver tus mensajes.")
                    )
                val chatsRes = chatRepository.getChatsForUser(userId)
                if (chatsRes.isFailure) {
                    return@withContext Result.failure<Pair<String, List<ChatPreviewItem>>>(
                        chatsRes.exceptionOrNull() ?: Exception("Error al cargar chats")
                    )
                }

                val chats = chatsRes.getOrDefault(emptyList())
                val items = coroutineScope {
                    chats.map { chat ->
                        async {
                            val otherUserId = if (chat.userAId == userId) chat.userBId else chat.userAId
                            val profileDeferred = async { profileRepository.getProfile(otherUserId).getOrNull() }
                            val messagesDeferred = async { chatRepository.getMessages(chat.id).getOrDefault(emptyList()) }

                            val otherProfile = profileDeferred.await()
                            val messages = messagesDeferred.await()
                            val lastMsg = messages.lastOrNull()

                            ChatPreviewItem(
                                id = chat.id,
                                otherUserId = otherUserId,
                                providerName = otherProfile?.displayName?.ifBlank { null } ?: "Usuario",
                                profession = otherProfile?.bio?.ifBlank { null } ?: "CamellAndo",
                                lastMessage = lastMsg?.content ?: "Sin mensajes aún",
                                time = formatTime(lastMsg?.createdAt ?: chat.createdAt),
                                unreadCount = 0
                            )
                        }
                    }.awaitAll()
                }
                Result.success(userId to items)
            }

            if (result.isSuccess) {
                val (userId, items) = result.getOrThrow()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUserId = userId,
                        chats = items,
                        errorMessage = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = result.exceptionOrNull()?.localizedMessage
                            ?: "No se pudieron cargar los mensajes."
                    )
                }
            }
        }
    }

    fun seleccionarChat(chatId: String) {
        val currentUserId = _uiState.value.currentUserId
        _uiState.update { it.copy(selectedChatId = chatId, activeMessages = emptyList()) }
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            chatRepository.observeMessages(chatId)
                .catch { /* fallback handled below */ }
                .collect { rawMessages ->
                    val mapped = rawMessages.map { msg ->
                        ChatMessageItem(
                            id = msg.id,
                            senderId = msg.senderId,
                            text = msg.content,
                            timestamp = formatTime(msg.createdAt),
                            isFromMe = currentUserId != null && msg.senderId == currentUserId
                        )
                    }
                    _uiState.update { state ->
                        val updatedChats = state.chats.map { chat ->
                            if (chat.id == chatId && mapped.isNotEmpty()) {
                                val last = mapped.last()
                                chat.copy(lastMessage = last.text, time = last.timestamp)
                            } else {
                                chat
                            }
                        }
                        state.copy(activeMessages = mapped, chats = updatedChats)
                    }
                }
        }
    }

    fun cerrarChat() {
        messagesJob?.cancel()
        messagesJob = null
        _uiState.update { it.copy(selectedChatId = null, activeMessages = emptyList()) }
    }

    fun enviarMensaje(texto: String) {
        val chatId = _uiState.value.selectedChatId ?: return
        val userId = _uiState.value.currentUserId ?: return
        val content = texto.trim()
        if (content.isBlank() || _uiState.value.isSending) return

        _uiState.update { it.copy(isSending = true) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                chatRepository.sendMessage(chatId, userId, content)
            }
            if (res.isSuccess) {
                val msg = res.getOrThrow()
                val newItem = ChatMessageItem(
                    id = msg.id,
                    senderId = msg.senderId,
                    text = msg.content,
                    timestamp = formatTime(msg.createdAt),
                    isFromMe = true
                )
                _uiState.update { state ->
                    val exists = state.activeMessages.any { it.id == newItem.id }
                    val updatedMsgs = if (exists) state.activeMessages else state.activeMessages + newItem
                    val updatedChats = state.chats.map { c ->
                        if (c.id == chatId) c.copy(lastMessage = newItem.text, time = newItem.timestamp) else c
                    }
                    state.copy(
                        isSending = false,
                        activeMessages = updatedMsgs,
                        chats = updatedChats
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isSending = false,
                        errorMessage = res.exceptionOrNull()?.localizedMessage ?: "No se pudo enviar el mensaje."
                    )
                }
            }
        }
    }

    private fun formatTime(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val clean = isoDate.substringBefore('.').substringBefore('+').substringBefore('Z')
            val date = parser.parse(clean) ?: return isoDate.take(10)
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        } catch (_: Exception) {
            isoDate.take(10)
        }
    }
}
