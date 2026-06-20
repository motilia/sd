package com.sd.laborator.shared.messaging

interface MessageListener {
    suspend fun startListening(onMessage: suspend (String) -> Unit)
    fun stopListening()
}
