package com.example.camellando.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PostCommentDto(
    val id: String,

    @SerialName("post_id")
    val postId: String,

    @SerialName("user_id")
    val userId: String,

    @SerialName("parent_comment_id")
    val parentCommentId: String? = null,

    val content: String,

    @SerialName("created_at")
    val createdAt: String
)

@Serializable
data class CreatePostCommentDto(
    @SerialName("post_id")
    val postId: String,

    @SerialName("user_id")
    val userId: String,

    @SerialName("parent_comment_id")
    val parentCommentId: String? = null,

    val content: String
)
