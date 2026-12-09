package com.example.camellando.data.model

data class ChatMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val content: String,
    val createdAt: String,
    val editedAt: String? = null,
    val deletedAt: String? = null,
    val attachmentPath: String? = null,
    val attachmentName: String? = null,
    val attachmentMimeType: String? = null,
    val attachmentSizeBytes: Long? = null,
    val deliveredAt: String? = null,
    val readAt: String? = null
)
