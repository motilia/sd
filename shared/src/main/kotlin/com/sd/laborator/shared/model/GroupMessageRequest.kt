package com.sd.laborator.shared.model

data class GroupMessageRequest(
    val recipientIds: List<Int>,
    val content: String
)
