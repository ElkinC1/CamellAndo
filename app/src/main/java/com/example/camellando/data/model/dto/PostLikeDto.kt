package com.example.camellando.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PostLikeDto(
    val id: String,

    @SerialName("post_id")
    val postId: String,

    @SerialName("user_id")
    val userId: String,

    @SerialName("created_at")
    val createdAt: String
)

@Serializable
data class CreatePostLikeDto(
    @SerialName("post_id")
    val postId: String,

    @SerialName("user_id")
    val userId: String
)
