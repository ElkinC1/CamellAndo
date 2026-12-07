package com.example.camellando.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PostCommentLikeDto(
    val id: String,

    @SerialName("comment_id")
    val commentId: String,

    @SerialName("user_id")
    val userId: String,

    @SerialName("created_at")
    val createdAt: String
)

@Serializable
data class CreatePostCommentLikeDto(
    @SerialName("comment_id")
    val commentId: String,

    @SerialName("user_id")
    val userId: String
)
