package com.sd.laborator.groupweb

import com.sd.laborator.shared.messaging.MessageFormatter
import com.sd.laborator.shared.messaging.TcpMessagePublisher
import com.sd.laborator.shared.model.GroupMessageRequest
import com.sd.laborator.shared.service.InMemoryStudentRepository
import com.sd.laborator.shared.service.StudentService
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

interface GroupMessageService {
    suspend fun sendGroupMessage(request: GroupMessageRequest)
}

class DefaultGroupMessageService(
    private val messagePublisher: TcpMessagePublisher
) : GroupMessageService {

    override suspend fun sendGroupMessage(request: GroupMessageRequest) {
        val event = MessageFormatter.groupRequest(request.recipientIds, request.content)
        messagePublisher.connect()
        try {
            messagePublisher.publish(event)
        } finally {
            messagePublisher.disconnect()
        }
    }
}

class GroupController(
    private val studentService: StudentService,
    private val groupMessageService: GroupMessageService
) {
    suspend fun sendMessage(parameters: Parameters): String {
        val selectedIds = parameters.getAll("students")?.map { it.toInt() } ?: emptyList()
        val content = parameters["message"]?.trim().orEmpty()

        if (selectedIds.isEmpty() || content.isBlank()) {
            return "Selecteaza cel putin un student si introdu un mesaj."
        }

        groupMessageService.sendGroupMessage(GroupMessageRequest(selectedIds, content))
        return "Mesajul a fost trimis catre subgrupul: ${selectedIds.joinToString(", ")}"
    }

    fun buildIndexPage(): String {
        val studentCheckboxes = studentService.getAllStudents().joinToString("\n") { student ->
            """
            <div class="student">
              <label>
                <input type="checkbox" name="students" value="${student.id}">
                ${student.name} (@${student.username})
              </label>
            </div>
            """.trimIndent()
        }

        return """
            <!DOCTYPE html>
            <html lang="ro">
            <head>
              <meta charset="UTF-8">
              <title>SPLSD-41 - Mesaj catre subgrup</title>
              <style>
                body { font-family: Arial, sans-serif; margin: 2rem; }
                .student { margin: 0.4rem 0; }
                textarea { width: 100%; max-width: 500px; height: 100px; }
                button { margin-top: 1rem; padding: 0.5rem 1rem; }
                .info { color: #444; margin-bottom: 1rem; }
              </style>
            </head>
            <body>
              <h1>Trimitere mesaj multicast</h1>
              <p class="info">Selecteaza studentii din subgrup si introdu mesajul. Cererea este trimisa ca eveniment GroupMessageRequested.</p>
              <form action="/send" method="post">
                $studentCheckboxes
                <br>
                <label>Mesaj:</label><br>
                <textarea name="message" placeholder="Ex: Salut colegi, ne vedem la laborator!"></textarea><br>
                <button type="submit">Trimite mesaj</button>
              </form>
            </body>
            </html>
        """.trimIndent()
    }

    fun buildResultPage(result: String): String {
        return """
            <!DOCTYPE html>
            <html lang="ro">
            <head><meta charset="UTF-8"><title>Rezultat trimitere</title></head>
            <body>
              <h1>Rezultat</h1>
              <p>$result</p>
              <p><a href="/">Inapoi</a></p>
            </body>
            </html>
        """.trimIndent()
    }
}

fun main() {
    val messageManagerHost = System.getenv("MESSAGE_MANAGER_HOST") ?: "localhost"
    val messageManagerPort = System.getenv("MESSAGE_MANAGER_PORT")?.toIntOrNull() ?: 1500
    val webPort = System.getenv("GROUP_WEB_PORT")?.toIntOrNull() ?: 9080

    val studentService: StudentService = InMemoryStudentRepository()
    val messagePublisher = TcpMessagePublisher(messageManagerHost, messageManagerPort)
    val groupMessageService: GroupMessageService = DefaultGroupMessageService(messagePublisher)
    val groupController = GroupController(studentService, groupMessageService)

    embeddedServer(Netty, port = webPort) {
        routing {
            get("/") {
                call.respondText(groupController.buildIndexPage(), ContentType.Text.Html)
            }
            post("/send") {
                val result = groupController.sendMessage(call.receiveParameters())
                call.respondText(groupController.buildResultPage(result), ContentType.Text.Html)
            }
        }
    }.start(wait = true)
}
