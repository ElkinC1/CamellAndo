package com.example.camellando.data.repository.remote

import com.example.camellando.data.model.Chat
import com.example.camellando.data.model.ChatMessage
import com.example.camellando.data.model.dto.ChatDto
import com.example.camellando.data.model.dto.ChatMessageDto
import com.example.camellando.data.model.dto.CreateChatMessageDto
import com.example.camellando.data.model.mapper.toDomain
import com.example.camellando.data.repository.ChatRepository
import com.example.camellando.data.repository.repositorySafeCall
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.annotations.SupabaseExperimental
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.selectAsFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject

class SupabaseChatRepository @Inject constructor(
    private val supabase: SupabaseClient
) : ChatRepository {

    override suspend fun getChatsForUser(userId: String): Result<List<Chat>> =
        repositorySafeCall {
            val asUserA = supabase.from("chats").select {
                filter { eq("user_a_id", userId) }
            }.decodeList<ChatDto>()
            val asUserB = supabase.from("chats").select {
                filter { eq("user_b_id", userId) }
            }.decodeList<ChatDto>()

            (asUserA + asUserB)
                .distinctBy { it.id }
                .map { it.toDomain() }
        }

    @OptIn(SupabaseExperimental::class)
    override fun observeChatsForUser(userId: String): Flow<List<Chat>> {
        val asUserA = supabase.from("chats").selectAsFlow(
            primaryKey = ChatDto::id,
            filter = FilterOperation("user_a_id", FilterOperator.EQ, userId)
        )
        val asUserB = supabase.from("chats").selectAsFlow(
            primaryKey = ChatDto::id,
            filter = FilterOperation("user_b_id", FilterOperator.EQ, userId)
        )
        return combine(asUserA, asUserB) { chatsAsA, chatsAsB ->
            (chatsAsA + chatsAsB).distinctBy { it.id }.map { it.toDomain() }
        }
    }

    override suspend fun findChatBetweenUsers(
        firstUserId: String,
        secondUserId: String
    ): Result<Chat?> = repositorySafeCall {
        val (userA, userB) = orderedIds(firstUserId, secondUserId)
        supabase.from("chats").select {
            filter {
                eq("user_a_id", userA)
                eq("user_b_id", userB)
            }
        }.decodeList<ChatDto>().firstOrNull()?.toDomain()
    }

    override suspend fun getOrCreateChat(
        firstUserId: String,
        secondUserId: String
    ): Result<Chat> = repositorySafeCall {
        require(firstUserId != secondUserId) { "Un usuario no puede abrir un chat consigo mismo." }
        require(supabase.auth.currentUserOrNull()?.id == firstUserId) {
            "La sesión autenticada no coincide con el usuario que inicia el chat."
        }
        supabase.postgrest.rpc(
            "get_or_create_chat",
            buildJsonObject { put("p_other_user_id", secondUserId) }
        ).decodeSingle<ChatDto>().toDomain()
    }

    override suspend fun getMessages(chatId: String): Result<List<ChatMessage>> =
        repositorySafeCall {
            supabase.from("chat_messages").select {
                filter { eq("chat_id", chatId) }
            }.decodeList<ChatMessageDto>().map { it.toDomain() }
        }

    @OptIn(SupabaseExperimental::class)
    override fun observeMessages(chatId: String): Flow<List<ChatMessage>> =
        supabase.from("chat_messages").selectAsFlow(
            primaryKey = ChatMessageDto::id,
            filter = FilterOperation("chat_id", FilterOperator.EQ, chatId)
        ).map { messages -> messages.map { it.toDomain() } }

    override suspend fun sendMessage(
        chatId: String,
        senderId: String,
        body: String,
        attachmentPath: String?,
        attachmentName: String?,
        attachmentMimeType: String?,
        attachmentSizeBytes: Long?
    ): Result<ChatMessage> = repositorySafeCall {
        require(supabase.auth.currentUserOrNull()?.id == senderId) {
            "La sesión autenticada no coincide con el emisor del mensaje."
        }
        require(body.isNotBlank() || attachmentPath != null) { "Escribe un mensaje o adjunta un archivo." }
        val dto = CreateChatMessageDto(
            chatId = chatId,
            senderId = senderId,
            content = body.ifBlank { attachmentName ?: "Archivo adjunto" },
            attachmentPath = attachmentPath,
            attachmentName = attachmentName,
            attachmentMimeType = attachmentMimeType,
            attachmentSizeBytes = attachmentSizeBytes
        )
        supabase.from("chat_messages")
            .insert(dto) { select() }
            .decodeSingle<ChatMessageDto>()
            .toDomain()
    }

    override suspend fun markChatRead(chatId: String): Result<Unit> = repositorySafeCall {
        supabase.postgrest.rpc(
            "mark_chat_read",
            buildJsonObject { put("p_chat_id", chatId) }
        )
        Unit
    }

    override suspend fun markChatDelivered(chatId: String): Result<Unit> = repositorySafeCall {
        supabase.postgrest.rpc(
            "mark_chat_delivered",
            buildJsonObject { put("p_chat_id", chatId) }
        )
        Unit
    }

    override suspend fun editMessage(messageId: String, body: String): Result<ChatMessage> =
        repositorySafeCall {
            require(body.isNotBlank()) { "El mensaje no puede quedar vacío." }
            supabase.postgrest.rpc(
                "edit_chat_message",
                buildJsonObject {
                    put("p_message_id", messageId)
                    put("p_body", body.trim())
                }
            ).decodeSingle<ChatMessageDto>().toDomain()
        }

    override suspend fun deleteMessage(messageId: String): Result<ChatMessage> =
        repositorySafeCall {
            supabase.postgrest.rpc(
                "delete_chat_message",
                buildJsonObject { put("p_message_id", messageId) }
            ).decodeSingle<ChatMessageDto>().toDomain()
        }

    private fun orderedIds(firstUserId: String, secondUserId: String): Pair<String, String> =
        if (firstUserId <= secondUserId) firstUserId to secondUserId else secondUserId to firstUserId
}
