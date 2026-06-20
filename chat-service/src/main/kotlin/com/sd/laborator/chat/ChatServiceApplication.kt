package com.sd.laborator.chat

import com.sd.laborator.shared.events.MessageTypes
import com.sd.laborator.shared.events.ServiceRoles
import com.sd.laborator.shared.messaging.MessageFormatter
import com.sd.laborator.shared.messaging.TcpMessageConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.system.exitProcess

class QuestionRepository(databasePath: String) {
    private val questionDatabase: List<Pair<String, String>>

    init {
        val databaseLines = File(databasePath).readLines()
        questionDatabase = databaseLines.chunked(2)
            .filter { it.size == 2 }
            .map { Pair(it[0], it[1]) }
    }

    fun findAnswer(question: String): String? =
        questionDatabase.firstOrNull { it.first == question }?.second
}

class ChatMessageHandler(
    private val studentId: Int,
    private val questionRepository: QuestionRepository,
    private val messageConnection: TcpMessageConnection
) {
    suspend fun handle(message: String) {
        val parts = message.split(" ", limit = 3)
        if (parts.isEmpty()) return

        when (parts[0]) {
            MessageTypes.INTREBARE -> handleQuestion(parts)
            MessageTypes.CHAT_MESSAGE -> handleChatMessage(message)
        }
    }

    private suspend fun handleQuestion(parts: List<String>) {
        if (parts.size < 3) return
        val replyPort = parts[1]
        val question = parts[2]
        println("[$studentId] Intrebare primita: \"$question\"")

        val answer = questionRepository.findAnswer(question)
        if (answer != null) {
            val response = "${MessageTypes.RASPUNS} $replyPort $answer"
            println("[$studentId] Trimit raspuns: \"$answer\"")
            messageConnection.publish(response)
        }
    }

    private fun handleChatMessage(message: String) {
        val chatMessage = MessageFormatter.parseChatMessage(message) ?: return
        if (chatMessage.recipientId != studentId) return

        println("[$studentId] Mesaj multicast primit: \"${chatMessage.content}\"")
    }
}

class ChatServiceApplication(
    private val studentId: Int = System.getenv("STUDENT_ID")?.toIntOrNull() ?: 1,
    private val studentName: String = System.getenv("STUDENT_NAME") ?: "Student",
    private val messageManagerHost: String = System.getenv("MESSAGE_MANAGER_HOST") ?: "localhost",
    private val databasePath: String = System.getenv("QUESTIONS_DATABASE") ?: "questions_database.txt"
) {
    companion object {
        const val MESSAGE_MANAGER_PORT = 1500
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun run() = runBlocking {
        val messageConnection = TcpMessageConnection(messageManagerHost, MESSAGE_MANAGER_PORT)
        messageConnection.connect()
        messageConnection.register("${MessageTypes.REGISTER} ${ServiceRoles.STUDENT} $studentId")

        val questionRepository = try {
            QuestionRepository(databasePath)
        } catch (e: Exception) {
            println("Nu am gasit baza de date cu intrebari: $databasePath")
            exitProcess(1)
        }

        val handler = ChatMessageHandler(studentId, questionRepository, messageConnection)

        println("ChatService ($studentName, id=$studentId) conectat la MessageManager.")
        println("Astept intrebari si mesaje multicast...")

        scope.launch {
            messageConnection.startListening { message ->
                handler.handle(message)
            }
        }.join()
    }
}

fun main() {
    ChatServiceApplication().run()
}
