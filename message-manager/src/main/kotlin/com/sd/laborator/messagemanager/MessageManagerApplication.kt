package com.sd.laborator.messagemanager

import com.sd.laborator.shared.events.MessageTypes
import com.sd.laborator.shared.events.ServiceRoles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap

data class SubscriberConnection(
    val socket: Socket,
    val port: Int,
    var role: String? = null,
    var serviceId: String? = null
)

class SubscriberRegistry {
    private val byPort = ConcurrentHashMap<Int, SubscriberConnection>()
    private val byRoleAndId = ConcurrentHashMap<String, SubscriberConnection>()

    fun getByPort(port: Int): SubscriberConnection? = byPort[port]

    fun register(connection: SubscriberConnection) {
        byPort[connection.port] = connection
    }

    fun bindRole(connection: SubscriberConnection, role: String, serviceId: String) {
        connection.role = role
        connection.serviceId = serviceId
        byRoleAndId["$role:$serviceId"] = connection
    }

    fun remove(port: Int) {
        val connection = byPort.remove(port)
        connection?.let {
            if (it.role != null && it.serviceId != null) {
                byRoleAndId.remove("${it.role}:${it.serviceId}")
            }
        }
    }

    fun allExcept(port: Int): List<SubscriberConnection> =
        byPort.values.filter { it.port != port }

    fun byRole(role: String): List<SubscriberConnection> =
        byPort.values.filter { it.role == role }

    fun byRoleAndId(role: String, serviceId: String): SubscriberConnection? =
        byRoleAndId["$role:$serviceId"]
}

class MessageRouter(private val registry: SubscriberRegistry) {

    suspend fun route(senderPort: Int, message: String) {
        val parts = message.split(" ", limit = 3)
        if (parts.isEmpty()) return

        when (parts[0]) {
            MessageTypes.REGISTER -> handleRegister(senderPort, parts)
            MessageTypes.INTREBARE -> broadcastExcept(senderPort, message)
            MessageTypes.RASPUNS -> sendToPort(parts[1].toInt(), parts.getOrElse(2) { "" })
            MessageTypes.GROUP_REQUEST -> forwardToRole(ServiceRoles.MULTICAST, message)
            MessageTypes.CHAT_MESSAGE -> sendToStudent(parts[1], parts.getOrElse(2) { "" })
            MessageTypes.MULTICAST_CREATED -> broadcastExcept(senderPort, message)
        }
    }

    private fun handleRegister(senderPort: Int, parts: List<String>) {
        if (parts.size < 3) return
        val connection = registry.getByPort(senderPort) ?: return
        registry.bindRole(connection, parts[1], parts[2])
        println("Inregistrat subscriber: ${parts[1]}:${parts[2]} (port ${senderPort})")
    }

    private suspend fun broadcastExcept(senderPort: Int, message: String) {
        registry.allExcept(senderPort).forEach { subscriber ->
            sendRaw(subscriber.socket, message)
        }
    }

    private suspend fun forwardToRole(role: String, message: String) {
        registry.byRole(role).forEach { subscriber ->
            sendRaw(subscriber.socket, message)
        }
    }

    private suspend fun sendToStudent(studentId: String, content: String) {
        val subscriber = registry.byRoleAndId(ServiceRoles.STUDENT, studentId)
        subscriber?.let {
            sendRaw(it.socket, "${MessageTypes.CHAT_MESSAGE} $studentId $content")
        }
    }

    private suspend fun sendToPort(destinationPort: Int, content: String) {
        val subscriber = registry.getByPort(destinationPort)
        subscriber?.let {
            sendRaw(it.socket, content)
        }
    }

    private suspend fun sendRaw(socket: Socket, message: String) {
        socket.getOutputStream().write("$message\n".toByteArray())
        socket.getOutputStream().flush()
    }
}

class MessageManagerMicroservice(
    private val registry: SubscriberRegistry = SubscriberRegistry(),
    private val router: MessageRouter = MessageRouter(registry),
    private val port: Int = MESSAGE_MANAGER_PORT
) {
    companion object {
        const val MESSAGE_MANAGER_PORT = 1500
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun run() {
        val serverSocket = ServerSocket(port)
        println("MessageManagerMicroservice ruleaza pe portul: ${serverSocket.localPort}")
        println("Se asteapta conexiuni si mesaje...")

        while (true) {
            val clientConnection = serverSocket.accept()
            val clientPort = clientConnection.port
            registry.register(SubscriberConnection(clientConnection, clientPort))

            scope.launch {
                handleClient(clientConnection, clientPort)
            }
        }
    }

    private suspend fun handleClient(clientConnection: Socket, clientPort: Int) {
        println("Subscriber conectat: ${clientConnection.inetAddress.hostAddress}:$clientPort")

        val reader = BufferedReader(InputStreamReader(clientConnection.inputStream))
        try {
            while (true) {
                val receivedMessage = reader.readLine() ?: break
                println("Primit mesaj de la $clientPort: $receivedMessage")
                router.route(clientPort, receivedMessage)
            }
        } catch (e: Exception) {
            println("Conexiunea $clientPort s-a inchis: ${e.message}")
        } finally {
            println("Subscriber-ul $clientPort s-a deconectat.")
            registry.remove(clientPort)
            reader.close()
            clientConnection.close()
        }
    }
}

fun main() {
    MessageManagerMicroservice().run()
}
