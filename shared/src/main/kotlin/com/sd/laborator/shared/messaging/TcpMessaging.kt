package com.sd.laborator.shared.messaging

import com.sd.laborator.shared.events.MessageTypes
import com.sd.laborator.shared.model.ChatMessage
import com.sd.laborator.shared.model.GroupMessageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.Socket

class TcpMessagePublisher(
    private val host: String,
    private val port: Int,
    private val registrationMessage: String? = null
) : MessagePublisher {

    private var socket: Socket? = null
    private var outputStream: OutputStream? = null

    override suspend fun connect() {
        withContext(Dispatchers.IO) {
            val activeSocket = Socket(host, port)
            socket = activeSocket
            outputStream = activeSocket.getOutputStream()

            registrationMessage?.let { message ->
                activeSocket.getOutputStream().write("$message\n".toByteArray())
            }
        }
    }

    override suspend fun publish(message: String) {
        withContext(Dispatchers.IO) {
            val stream = outputStream ?: error("Publisher nu este conectat la MessageManager.")
            stream.write("$message\n".toByteArray())
            stream.flush()
        }
    }

    override fun disconnect() {
        socket?.close()
        socket = null
        outputStream = null
    }
}

class TcpMessageListener(
    private val host: String,
    private val port: Int,
    private val registrationMessage: String
) : MessageListener {

    private var socket: Socket? = null
    private var running = false

    override suspend fun startListening(onMessage: suspend (String) -> Unit) {
        withContext(Dispatchers.IO) {
            val activeSocket = Socket(host, port)
            socket = activeSocket
            running = true

            activeSocket.getOutputStream().write("$registrationMessage\n".toByteArray())
            val reader = BufferedReader(InputStreamReader(activeSocket.inputStream))

            while (running) {
                val line = reader.readLine() ?: break
                onMessage(line)
            }
        }
    }

    override fun stopListening() {
        running = false
        socket?.close()
        socket = null
    }
}

class InMemoryMessagePublisher : MessagePublisher {
    val publishedMessages = mutableListOf<String>()

    override suspend fun connect() = Unit

    override suspend fun publish(message: String) {
        publishedMessages.add(message)
    }

    override fun disconnect() = Unit
}

object MessageFormatter {
    fun groupRequest(recipientIds: List<Int>, content: String): String {
        val ids = recipientIds.joinToString(",")
        return "${MessageTypes.GROUP_REQUEST} $ids $content"
    }

    fun chatMessage(recipientId: Int, content: String): String {
        return "${MessageTypes.CHAT_MESSAGE} $recipientId $content"
    }

    fun multicastCreated(recipientIds: List<Int>, content: String): String {
        val ids = recipientIds.joinToString(",")
        return "${MessageTypes.MULTICAST_CREATED} $ids $content"
    }

    fun parseGroupRequest(message: String): GroupMessageRequest? {
        val parts = message.split(" ", limit = 3)
        if (parts.size < 3 || parts[0] != MessageTypes.GROUP_REQUEST) {
            return null
        }

        val recipientIds = parts[1].split(",")
            .filter { it.isNotBlank() }
            .map { it.toInt() }

        return GroupMessageRequest(recipientIds, parts[2])
    }

    fun parseChatMessage(message: String): ChatMessage? {
        val parts = message.split(" ", limit = 3)
        if (parts.size < 3 || parts[0] != MessageTypes.CHAT_MESSAGE) {
            return null
        }

        return ChatMessage(parts[1].toInt(), parts[2])
    }
}
