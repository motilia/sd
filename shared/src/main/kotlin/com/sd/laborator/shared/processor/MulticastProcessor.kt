package com.sd.laborator.shared.processor

import com.sd.laborator.shared.model.GroupMessageRequest

interface MulticastProcessor {
    suspend fun processGroupRequest(request: GroupMessageRequest)
}
