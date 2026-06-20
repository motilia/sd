package com.sd.laborator.shared.processor

import com.sd.laborator.shared.messaging.MessageFormatter
import com.sd.laborator.shared.messaging.MessagePublisher
import com.sd.laborator.shared.model.GroupMessageRequest

class DefaultMulticastProcessor(
    private val messagePublisher: MessagePublisher
) : MulticastProcessor {

    override suspend fun processGroupRequest(request: GroupMessageRequest) {
        messagePublisher.publish(MessageFormatter.multicastCreated(request.recipientIds, request.content))

        for (recipientId in request.recipientIds) {
            val individualMessage = MessageFormatter.chatMessage(recipientId, request.content)
            messagePublisher.publish(individualMessage)
        }
    }
}
