package com.sd.laborator.multicast

import com.sd.laborator.shared.events.MessageTypes
import com.sd.laborator.shared.events.ServiceRoles
import com.sd.laborator.shared.messaging.MessageFormatter
import com.sd.laborator.shared.messaging.TcpMessageConnection
import com.sd.laborator.shared.processor.DefaultMulticastProcessor
import com.sd.laborator.shared.processor.MulticastProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MulticastMessageListener(
    private val messageConnection: TcpMessageConnection,
    private val multicastProcessor: MulticastProcessor
) {
    suspend fun start() {
        messageConnection.startListening { message ->
            if (message.startsWith(MessageTypes.GROUP_REQUEST)) {
                val request = MessageFormatter.parseGroupRequest(message)
                if (request != null) {
                    println("Eveniment GroupMessageRequested: destinatari=${request.recipientIds}, mesaj=\"${request.content}\"")
                    multicastProcessor.processGroupRequest(request)
                    println("Eveniment MulticastMessageCreated: ${request.recipientIds.size} mesaje individuale publicate.")
                }
            }
        }
    }
}

class MulticastProcessorApplication(
    private val messageManagerHost: String = System.getenv("MESSAGE_MANAGER_HOST") ?: "localhost",
    private val messageManagerPort: Int = MESSAGE_MANAGER_PORT
) {
    companion object {
        const val MESSAGE_MANAGER_PORT = 1500
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun run() = runBlocking {
        val messageConnection = TcpMessageConnection(messageManagerHost, messageManagerPort)
        messageConnection.connect()
        messageConnection.register("${MessageTypes.REGISTER} ${ServiceRoles.MULTICAST} processor")

        val multicastProcessor: MulticastProcessor = DefaultMulticastProcessor(messageConnection)
        val listener = MulticastMessageListener(messageConnection, multicastProcessor)

        println("MulticastProcessor conectat la MessageManager.")
        println("Astept evenimente GroupMessageRequested...")

        scope.launch {
            listener.start()
        }.join()
    }
}

fun main() {
    MulticastProcessorApplication().run()
}
