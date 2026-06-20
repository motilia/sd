package com.sd.laborator.shared.messaging

interface MessagePublisher {
    suspend fun connect()
    suspend fun publish(message: String)
    fun disconnect()
}
