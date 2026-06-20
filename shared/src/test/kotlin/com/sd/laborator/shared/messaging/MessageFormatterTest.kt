package com.sd.laborator.shared.messaging

import com.sd.laborator.shared.events.MessageTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MessageFormatterTest {

    @Test
    fun `parseaza GroupMessageRequested`() {
        val message = "${MessageTypes.GROUP_REQUEST} 1,2,3 Salut colegi!"

        val request = MessageFormatter.parseGroupRequest(message)

        assertNotNull(request)
        assertEquals(listOf(1, 2, 3), request?.recipientIds)
        assertEquals("Salut colegi!", request?.content)
    }

    @Test
    fun `parseaza ChatMessage`() {
        val message = "${MessageTypes.CHAT_MESSAGE} 2 Mesaj individual"

        val chatMessage = MessageFormatter.parseChatMessage(message)

        assertNotNull(chatMessage)
        assertEquals(2, chatMessage?.recipientId)
        assertEquals("Mesaj individual", chatMessage?.content)
    }
}
