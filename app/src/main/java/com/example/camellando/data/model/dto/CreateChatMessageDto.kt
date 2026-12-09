package com.example.camellando.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CreateChatMessageDto(
    @SerialName("chat_id")
    val chatId: String,

    @SerialName("sender_id")
    val senderId: String,

    @SerialName("body")
    val content: String,

    @SerialName("attachment_path")
    val attachmentPath: String? = null,

    @SerialName("attachment_name")
    val attachmentName: String? = null,

    @SerialName("attachment_mime_type")
    val attachmentMimeType: String? = null,

    @SerialName("attachment_size_bytes")
    val attachmentSizeBytes: Long? = null
)
