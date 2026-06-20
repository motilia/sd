package com.sd.laborator.shared.model

data class ChatMessage(
    val recipientId: Int,
    val content: String,
    val sender: String = "group-web"
)
