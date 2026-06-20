package com.sd.laborator.teacher

import com.sd.laborator.shared.events.MessageTypes
import com.sd.laborator.shared.events.ServiceRoles
import com.sd.laborator.shared.messaging.TcpMessageConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.system.exitProcess

class TeacherMicroservice(
    private val messageManagerHost: String = System.getenv("MESSAGE_MANAGER_HOST") ?: "localhost",
    private val messageManagerPort: Int = MESSAGE_MANAGER_PORT,
    private val teacherPort: Int = TEACHER_PORT
) {
    companion object {
        const val MESSAGE_MANAGER_PORT = 1500
        const val TEACHER_PORT = 1600
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var messageConnection: TcpMessageConnection

    private suspend fun subscribeToMessageManager() {
        try {
            messageConnection = TcpMessageConnection(messageManagerHost, messageManagerPort)
            messageConnection.connect()
            messageConnection.setSoTimeout(5000)
            messageConnection.register("${MessageTypes.REGISTER} ${ServiceRoles.TEACHER} main")
            println("M-am conectat la MessageManager!")
        } catch (e: Exception) {
            println("Nu ma pot conecta la MessageManager!")
            exitProcess(1)
        }
    }

    fun run() = runBlocking {
        subscribeToMessageManager()

        val teacherServerSocket = ServerSocket(teacherPort)
        println("TeacherMicroservice ruleaza pe portul: ${teacherServerSocket.localPort}")
        println("Se asteapta cereri (intrebari)...")

        while (true) {
            val clientConnection = teacherServerSocket.accept()

            scope.launch {
                handleQuestion(clientConnection)
            }
        }
    }

    private suspend fun handleQuestion(clientConnection: Socket) {
        println("Cerere de la: ${clientConnection.inetAddress.hostAddress}:${clientConnection.port}")

        val clientReader = BufferedReader(InputStreamReader(clientConnection.inputStream))
        val receivedQuestion = clientReader.readLine() ?: run {
            clientConnection.close()
            return
        }

        val replyPort = messageConnection.localPort
        messageConnection.publish("${MessageTypes.INTREBARE} $replyPort $receivedQuestion")

        try {
            val receivedResponse = messageConnection.readLine()
            println("Raspuns primit: \"$receivedResponse\"")
            clientConnection.getOutputStream().write("${receivedResponse ?: "Fara raspuns"}\n".toByteArray())
        } catch (e: SocketTimeoutException) {
            println("Nu a venit niciun raspuns in timp util.")
            clientConnection.getOutputStream().write("Nu a raspuns nimeni la intrebare\n".toByteArray())
        } finally {
            clientConnection.close()
        }
    }
}

fun main() {
    TeacherMicroservice().run()
}
