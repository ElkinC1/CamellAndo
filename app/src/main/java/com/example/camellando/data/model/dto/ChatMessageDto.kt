package com.example.camellando.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChatMessageDto(
    val id: String,

    @SerialName("chat_id")
    val chatId: String,

    @SerialName("sender_id")
    val senderId: String,

    @SerialName("body")
    val content: String,

    @SerialName("created_at")
    val createdAt: String,

    @SerialName("edited_at")
    val editedAt: String? = null,

    @SerialName("deleted_at")
    val deletedAt: String? = null,

    @SerialName("attachment_path")
    val attachmentPath: String? = null,

    @SerialName("attachment_name")
    val attachmentName: String? = null,

    @SerialName("attachment_mime_type")
    val attachmentMimeType: String? = null,

    @SerialName("attachment_size_bytes")
    val attachmentSizeBytes: Long? = null,

    @SerialName("delivered_at")
    val deliveredAt: String? = null,

    @SerialName("read_at")
    val readAt: String? = null
)
