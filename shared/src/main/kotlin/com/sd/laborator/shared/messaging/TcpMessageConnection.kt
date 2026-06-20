package com.sd.laborator.shared.messaging

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Socket

/**
 * Conexiune TCP persistenta folosita atat pentru publicare cat si pentru ascultare.
 */
class TcpMessageConnection(
    private val host: String,
    private val port: Int
) : MessagePublisher, MessageListener {

    private var socket: Socket? = null
    private var reader: BufferedReader? = null
    private var running = false

    val localPort: Int
        get() = socket?.localPort ?: error("Conexiunea nu este deschisa.")

    override suspend fun connect() {
        withContext(Dispatchers.IO) {
            val activeSocket = Socket(host, port)
            socket = activeSocket
            reader = BufferedReader(InputStreamReader(activeSocket.inputStream))
        }
    }

    suspend fun register(registrationMessage: String) {
        publish(registrationMessage)
    }

    override suspend fun publish(message: String) {
        withContext(Dispatchers.IO) {
            val activeSocket = socket ?: error("Conexiunea nu este deschisa.")
            activeSocket.getOutputStream().write("$message\n".toByteArray())
            activeSocket.getOutputStream().flush()
        }
    }

    suspend fun readLine(): String? {
        return withContext(Dispatchers.IO) {
            reader?.readLine()
        }
    }

    fun setSoTimeout(timeout: Int) {
        socket?.soTimeout = timeout
    }

    override suspend fun startListening(onMessage: suspend (String) -> Unit) {
        withContext(Dispatchers.IO) {
            running = true
            while (running) {
                val line = reader?.readLine() ?: break
                onMessage(line)
            }
        }
    }

    override fun stopListening() {
        running = false
        disconnect()
    }

    override fun disconnect() {
        reader?.close()
        socket?.close()
        reader = null
        socket = null
    }
}
