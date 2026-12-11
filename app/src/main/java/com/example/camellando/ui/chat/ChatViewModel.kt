package com.example.camellando.ui.chat

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.camellando.data.model.ChatMessage
import com.example.camellando.data.repository.AuthRepository
import com.example.camellando.data.repository.ChatRepository
import com.example.camellando.data.repository.ProfileRepository
import com.example.camellando.data.repository.StorageRepository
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
import java.time.OffsetDateTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

data class ChatMessageItem(
    val id: String,
    val senderId: String,
    val text: String,
    val timestamp: String,
    val createdAtMillis: Long,
    val isFromMe: Boolean,
    val isEdited: Boolean,
    val isDeleted: Boolean,
    val attachmentPath: String? = null,
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val attachmentSizeBytes: Long? = null,
    val isDelivered: Boolean = false,
    val isRead: Boolean = false
)

data class ChatPreviewItem(
    val id: String,
    val otherUserId: String,
    val otherUserName: String,
    val otherUserAvatarUrl: String? = null,
    val profession: String,
    val lastMessage: String,
    val time: String,
    val unreadCount: Int = 0,
    val lastMessageCreatedAt: String = "",
    val lastReadAt: String? = null
)

data class ChatUiState(
    val isLoading: Boolean = true,
    val currentUserId: String? = null,
    val chats: List<ChatPreviewItem> = emptyList(),
    val selectedChatId: String? = null,
    val activeMessages: List<ChatMessageItem> = emptyList(),
    val isSending: Boolean = false,
    val isOpeningChat: Boolean = false,
    val lastSentMessageId: String? = null,
    val errorMessage: String? = null
) {
    val unreadMessagesCount: Int get() = chats.sumOf { it.unreadCount }
}

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val storageRepository: StorageRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var messagesJob: Job? = null
    private var chatListJob: Job? = null
    private var chatListUserId: String? = null
    private var knownChatIds: Set<String>? = null
    private val previewJobs = mutableMapOf<String, Job>()

    init {
        cargarChats()
        observarActualizacionesPerfil()
    }

    private fun observarActualizacionesPerfil() {
        viewModelScope.launch {
            profileRepository.profileUpdates.collect { updated ->
                val avatarUrl = resolveAvatarUrl(updated.avatarPath)
                _uiState.update { state ->
                    val updatedChats = state.chats.map { chat ->
                        if (chat.otherUserId == updated.id) {
                            chat.copy(
                                otherUserName = updated.displayName.ifBlank { chat.otherUserName },
                                otherUserAvatarUrl = avatarUrl,
                                profession = updated.occupation?.ifBlank { null }
                                    ?: updated.bio?.ifBlank { null }
                                    ?: chat.profession
                            )
                        } else {
                            chat
                        }
                    }
                    state.copy(chats = updatedChats)
                }
            }
        }
    }

    private fun resolveAvatarUrl(avatarPath: String?): String? =
        avatarPath?.takeIf { it.isNotBlank() }?.let { storageRepository.getPublicImageUrl(it) }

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
                            val messages = messagesDeferred.await().sortedBy { it.createdAt }
                            val lastMsg = messages.lastOrNull()
                            val readAt = if (chat.userAId == userId) chat.userALastReadAt else chat.userBLastReadAt

                            ChatPreviewItem(
                                id = chat.id,
                                otherUserId = otherUserId,
                                otherUserName = otherProfile?.displayName?.ifBlank { null } ?: "Usuario",
                                otherUserAvatarUrl = resolveAvatarUrl(otherProfile?.avatarPath),
                                profession = otherProfile?.occupation?.ifBlank { null }
                                    ?: otherProfile?.bio?.ifBlank { null }
                                    ?: "CamellAndo",
                                lastMessage = lastMsg?.content ?: "Sin mensajes aún",
                                time = formatTime(lastMsg?.createdAt ?: chat.createdAt),
                                unreadCount = messages.count { it.senderId != userId && isAfter(it.createdAt, readAt) },
                                lastMessageCreatedAt = lastMsg?.createdAt ?: chat.createdAt,
                                lastReadAt = readAt
                            )
                        }
                    }.awaitAll().sortedByDescending { it.lastMessageCreatedAt }
                }
                Result.success(userId to items)
            }

            if (result.isSuccess) {
                val (userId, items) = result.getOrThrow()
                if (_uiState.value.currentUserId != null && _uiState.value.currentUserId != userId) {
                    messagesJob?.cancel()
                    chatListJob?.cancel()
                    chatListUserId = null
                    knownChatIds = null
                    previewJobs.values.forEach { it.cancel() }
                    previewJobs.clear()
                }
                _uiState.update { state ->
                    val selectedChat = state.chats.firstOrNull { it.id == state.selectedChatId }
                    val mergedChats = (items + listOfNotNull(selectedChat))
                        .distinctBy { it.id }
                        .sortedByDescending { it.lastMessageCreatedAt }
                    state.copy(
                        isLoading = false,
                        currentUserId = userId,
                        chats = mergedChats,
                        errorMessage = null
                    )
                }
                observarListaChats(userId)
                items.forEach(::startPreviewWatcher)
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

    private fun observarListaChats(userId: String) {
        if (chatListUserId == userId && chatListJob?.isActive == true) return
        chatListJob?.cancel()
        chatListUserId = userId
        knownChatIds = null
        chatListJob = viewModelScope.launch {
            chatRepository.observeChatsForUser(userId)
                .catch { error ->
                    _uiState.update {
                        it.copy(errorMessage = error.localizedMessage ?: "No se pudo actualizar la lista de chats en tiempo real.")
                    }
                }
                .collect { latestChats ->
                    val latestIds = latestChats.map { it.id }.toSet()
                    val previousIds = knownChatIds
                    knownChatIds = latestIds
                    if (previousIds != null && latestIds != previousIds) {
                        cargarChats()
                    }
                }
        }
    }

    fun seleccionarChat(chatId: String) {
        val currentUserId = _uiState.value.currentUserId
        _uiState.update { it.copy(selectedChatId = chatId, activeMessages = emptyList()) }
        if (currentUserId == null) {
            _uiState.update { it.copy(errorMessage = "Inicia sesión para abrir esta conversación.") }
            return
        }
        observarMensajes(chatId, currentUserId)
        marcarLeidoLocal(chatId)
    }

    fun iniciarChatCon(otherUserId: String) {
        if (otherUserId.isBlank() || _uiState.value.isOpeningChat) return
        viewModelScope.launch {
            _uiState.update { it.copy(isOpeningChat = true, errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val currentUserId = authRepository.getCurrentUserId().getOrThrow()
                        ?: error("Inicia sesión para enviar mensajes.")
                    require(currentUserId != otherUserId) {
                        "No puedes iniciar una conversación contigo mismo."
                    }
                    val chat = chatRepository.getOrCreateChat(currentUserId, otherUserId).getOrThrow()
                    val profile = profileRepository.getProfile(otherUserId).getOrNull()
                    val messages = chatRepository.getMessages(chat.id)
                        .getOrDefault(emptyList())
                        .sortedBy { it.createdAt }
                    val lastMessage = messages.lastOrNull()
                    val preview = ChatPreviewItem(
                        id = chat.id,
                        otherUserId = otherUserId,
                        otherUserName = profile?.displayName?.ifBlank { null } ?: "Usuario",
                        otherUserAvatarUrl = resolveAvatarUrl(profile?.avatarPath),
                        profession = profile?.occupation?.ifBlank { null }
                            ?: profile?.bio?.ifBlank { null }
                            ?: "CamellAndo",
                        lastMessage = lastMessage?.content ?: "Sin mensajes aún",
                        time = formatTime(lastMessage?.createdAt ?: chat.createdAt),
                        lastMessageCreatedAt = lastMessage?.createdAt ?: chat.createdAt,
                        lastReadAt = if (chat.userAId == currentUserId) chat.userALastReadAt else chat.userBLastReadAt
                    )
                    Triple(currentUserId, chat, preview)
                }
            }

            result.onSuccess { (currentUserId, chat, preview) ->
                _uiState.update { state ->
                    val mergedChats = (state.chats.filterNot { it.id == chat.id } + preview)
                        .sortedByDescending { it.lastMessageCreatedAt }
                    state.copy(
                        isLoading = false,
                        isOpeningChat = false,
                        currentUserId = currentUserId,
                        chats = mergedChats,
                        selectedChatId = chat.id,
                        activeMessages = emptyList(),
                        errorMessage = null
                    )
                }
                observarMensajes(chat.id, currentUserId)
                startPreviewWatcher(preview)
                marcarLeidoLocal(chat.id)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isOpeningChat = false,
                        errorMessage = error.localizedMessage ?: "No se pudo iniciar el chat."
                    )
                }
            }
        }
    }

    private fun observarMensajes(chatId: String, currentUserId: String) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            chatRepository.observeMessages(chatId)
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            errorMessage = error.localizedMessage
                                ?: "Se perdió la conexión en tiempo real. Vuelve a abrir el chat."
                        )
                    }
                }
                .collect { rawMessages ->
                    val mapped = rawMessages.sortedBy { it.createdAt }.map { msg ->
                        ChatMessageItem(
                            id = msg.id,
                            senderId = msg.senderId,
                            text = if (msg.deletedAt != null) "Mensaje eliminado" else msg.content,
                            timestamp = formatTime(msg.createdAt),
                            createdAtMillis = parseTimeMillis(msg.createdAt),
                            isFromMe = msg.senderId == _uiState.value.currentUserId,
                            isEdited = msg.editedAt != null,
                            isDeleted = msg.deletedAt != null,
                            attachmentPath = msg.attachmentPath,
                            attachmentName = msg.attachmentName,
                            attachmentMimeType = msg.attachmentMimeType,
                            attachmentSizeBytes = msg.attachmentSizeBytes,
                            isDelivered = msg.deliveredAt != null,
                            isRead = msg.readAt != null
                        )
                    }
                    _uiState.update { state ->
                        val updatedChats = state.chats.map { chat ->
                            if (chat.id == chatId && mapped.isNotEmpty()) {
                                val last = mapped.last()
                                chat.copy(
                                    lastMessage = last.text,
                                    time = last.timestamp,
                                    lastMessageCreatedAt = rawMessages.maxByOrNull { it.createdAt }?.createdAt
                                        ?: chat.lastMessageCreatedAt,
                                    unreadCount = if (state.selectedChatId == chatId) 0 else rawMessages.count {
                                        it.senderId != currentUserId && isAfter(it.createdAt, chat.lastReadAt)
                                    }
                                )
                            } else {
                                chat
                            }
                        }.sortedByDescending { it.lastMessageCreatedAt }
                        state.copy(activeMessages = mapped, chats = updatedChats, errorMessage = null)
                    }
                    if (rawMessages.any { it.senderId != currentUserId && isAfter(it.createdAt, _uiState.value.chats.firstOrNull { c -> c.id == chatId }?.lastReadAt) }) {
                        marcarLeidoLocal(chatId)
                    }
                }
        }
    }

    fun cerrarChat() {
        messagesJob?.cancel()
        messagesJob = null
        _uiState.update { it.copy(selectedChatId = null, activeMessages = emptyList()) }
    }

    private fun marcarLeidoLocal(chatId: String) {
        val now = OffsetDateTime.now().toString()
        _uiState.update { state ->
            state.copy(chats = state.chats.map { if (it.id == chatId) it.copy(unreadCount = 0, lastReadAt = now) else it })
        }
        viewModelScope.launch(Dispatchers.IO) { chatRepository.markChatRead(chatId) }
    }

    private fun startPreviewWatcher(chat: ChatPreviewItem) {
        if (previewJobs.containsKey(chat.id)) return
        val userId = _uiState.value.currentUserId ?: return
        previewJobs[chat.id] = viewModelScope.launch {
            chatRepository.observeMessages(chat.id).catch { }.collect { messages ->
                if (messages.any { it.senderId != userId && it.deliveredAt == null }) {
                    chatRepository.markChatDelivered(chat.id)
                }
                val last = messages.maxByOrNull { it.createdAt }
                _uiState.update { state ->
                    state.copy(chats = state.chats.map { item ->
                        if (item.id != chat.id) item else {
                            val isOpen = state.selectedChatId == chat.id
                            item.copy(
                                lastMessage = last?.let { if (it.deletedAt != null) "Mensaje eliminado" else it.attachmentName ?: it.content } ?: item.lastMessage,
                                time = last?.let { formatTime(it.createdAt) } ?: item.time,
                                lastMessageCreatedAt = last?.createdAt ?: item.lastMessageCreatedAt,
                                unreadCount = if (isOpen) 0 else messages.count { it.senderId != userId && isAfter(it.createdAt, item.lastReadAt) }
                            )
                        }
                    }.sortedByDescending { it.lastMessageCreatedAt })
                }
            }
        }
    }

    private fun isAfter(value: String, threshold: String?): Boolean =
        threshold.isNullOrBlank() || parseTimeMillis(value) > parseTimeMillis(threshold)

    fun enviarAdjunto(uri: Uri, contentResolver: ContentResolver, caption: String) {
        val chatId = _uiState.value.selectedChatId ?: return
        val userId = _uiState.value.currentUserId ?: return
        if (_uiState.value.isSending) return
        _uiState.update { it.copy(isSending = true, errorMessage = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val mime = contentResolver.getType(uri) ?: "application/octet-stream"
                    val name = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
                    } ?: "archivo-${UUID.randomUUID()}"
                    val bytes = contentResolver.openInputStream(uri)?.use { input -> readLimited(input, MAX_ATTACHMENT_BYTES) }
                        ?: error("No se pudo leer el archivo seleccionado.")
                    val safeName = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
                    val path = "$userId/$chatId/${UUID.randomUUID()}-$safeName"
                    storageRepository.uploadChatAttachment(path, bytes, mime).getOrThrow()
                    val sent = chatRepository.sendMessage(
                        chatId, userId, caption.trim(), path, name, mime, bytes.size.toLong()
                    )
                    if (sent.isFailure) storageRepository.deleteChatAttachment(path)
                    sent.getOrThrow()
                }
            }
            result.onSuccess { sent ->
                _uiState.update { it.copy(isSending = false, lastSentMessageId = sent.id, errorMessage = null) }
            }.onFailure { error ->
                _uiState.update { it.copy(isSending = false, errorMessage = error.localizedMessage ?: "No se pudo enviar el archivo.") }
            }
        }
    }

    fun obtenerUrlAdjunto(path: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val url = withContext(Dispatchers.IO) {
                storageRepository.createChatAttachmentSignedUrl(path, 300).getOrNull()
            }
            onResult(url)
        }
    }

    private fun readLimited(input: java.io.InputStream, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) { "El archivo supera el límite de 20 MB." }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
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
                    createdAtMillis = parseTimeMillis(msg.createdAt),
                    isFromMe = msg.senderId == _uiState.value.currentUserId,
                    isEdited = msg.editedAt != null,
                    isDeleted = msg.deletedAt != null,
                    attachmentPath = msg.attachmentPath,
                    attachmentName = msg.attachmentName,
                    attachmentMimeType = msg.attachmentMimeType,
                    attachmentSizeBytes = msg.attachmentSizeBytes,
                    isDelivered = msg.deliveredAt != null,
                    isRead = msg.readAt != null
                )
                _uiState.update { state ->
                    val exists = state.activeMessages.any { it.id == newItem.id }
                    val updatedMsgs = if (exists) state.activeMessages else state.activeMessages + newItem
                    val updatedChats = state.chats.map { c ->
                        if (c.id == chatId) c.copy(
                            lastMessage = newItem.text,
                            time = newItem.timestamp,
                            lastMessageCreatedAt = msg.createdAt
                        ) else c
                    }
                    state.copy(
                        isSending = false,
                        activeMessages = updatedMsgs,
                        chats = updatedChats,
                        lastSentMessageId = msg.id,
                        errorMessage = null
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

    fun editarMensaje(messageId: String, body: String) {
        val cleanBody = body.trim()
        if (cleanBody.isBlank()) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                chatRepository.editMessage(messageId, cleanBody)
            }
            result.onSuccess { updated ->
                actualizarMensajeEnEstado(updated)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(errorMessage = error.localizedMessage ?: "No se pudo editar el mensaje.")
                }
            }
        }
    }

    fun eliminarMensaje(messageId: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                chatRepository.deleteMessage(messageId)
            }
            result.onSuccess { updated ->
                actualizarMensajeEnEstado(updated)
            }.onFailure { error ->
                _uiState.update {
                    it.copy(errorMessage = error.localizedMessage ?: "No se pudo eliminar el mensaje.")
                }
            }
        }
    }

    private fun actualizarMensajeEnEstado(message: ChatMessage) {
        val item = ChatMessageItem(
            id = message.id,
            senderId = message.senderId,
            text = if (message.deletedAt != null) "Mensaje eliminado" else message.content,
            timestamp = formatTime(message.createdAt),
            createdAtMillis = parseTimeMillis(message.createdAt),
            isFromMe = message.senderId == _uiState.value.currentUserId,
            isEdited = message.editedAt != null,
            isDeleted = message.deletedAt != null,
            attachmentPath = message.attachmentPath,
            attachmentName = message.attachmentName,
            attachmentMimeType = message.attachmentMimeType,
            attachmentSizeBytes = message.attachmentSizeBytes,
            isDelivered = message.deliveredAt != null,
            isRead = message.readAt != null
        )
        _uiState.update { state ->
            state.copy(
                activeMessages = state.activeMessages.map { if (it.id == item.id) item else it },
                chats = state.chats.map { chat ->
                    if (chat.id == message.chatId && state.activeMessages.lastOrNull()?.id == item.id) {
                        chat.copy(lastMessage = item.text, time = item.timestamp)
                    } else chat
                },
                errorMessage = null
            )
        }
    }

    private fun formatTime(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        return try {
            val instant = OffsetDateTime.parse(isoDate).toInstant()
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date.from(instant))
        } catch (_: Exception) {
            isoDate.take(10)
        }
    }

    private fun parseTimeMillis(isoDate: String): Long =
        runCatching { OffsetDateTime.parse(isoDate).toInstant().toEpochMilli() }
            .getOrDefault(0L)

    private companion object {
        const val MAX_ATTACHMENT_BYTES = 20 * 1024 * 1024
    }
}
