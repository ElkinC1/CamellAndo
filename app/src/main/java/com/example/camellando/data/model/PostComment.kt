package com.example.camellando.data.model

data class PostComment(
    val id: String,
    val postId: String,
    val userId: String,
    val parentCommentId: String? = null,
    val content: String,
    val createdAt: String
)
