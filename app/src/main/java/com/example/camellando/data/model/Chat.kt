package com.example.camellando.data.model

data class Chat(
    val id: String,
    val userAId: String,
    val userBId: String,
    val createdAt: String,
    val userALastReadAt: String? = null,
    val userBLastReadAt: String? = null
)
