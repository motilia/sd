package com.sd.laborator.shared.processor

import com.sd.laborator.shared.events.MessageTypes
import com.sd.laborator.shared.messaging.InMemoryMessagePublisher
import com.sd.laborator.shared.model.GroupMessageRequest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MulticastProcessorTest {

    @Test
    fun `proceseaza mesajul multicast in mesaje individuale`() = runBlocking {
        val publisher = InMemoryMessagePublisher()
        val processor: MulticastProcessor = DefaultMulticastProcessor(publisher)
        val request = GroupMessageRequest(listOf(1, 2, 3), "Salut subgrup!")

        processor.processGroupRequest(request)

        assertEquals(4, publisher.publishedMessages.size)
        assertTrue(publisher.publishedMessages[0].startsWith(MessageTypes.MULTICAST_CREATED))
        assertEquals("${MessageTypes.CHAT_MESSAGE} 1 Salut subgrup!", publisher.publishedMessages[1])
        assertEquals("${MessageTypes.CHAT_MESSAGE} 2 Salut subgrup!", publisher.publishedMessages[2])
        assertEquals("${MessageTypes.CHAT_MESSAGE} 3 Salut subgrup!", publisher.publishedMessages[3])
    }

    @Test
    fun `creeaza subgrup cu destinatari selectati`() {
        val request = GroupMessageRequest(listOf(1, 4), "Mesaj pentru Ana si Andrei")

        assertEquals(2, request.recipientIds.size)
        assertEquals(1, request.recipientIds[0])
        assertEquals(4, request.recipientIds[1])
    }
}
