package com.example.data

import kotlinx.coroutines.flow.Flow

class ChatRepository(private val dao: ChatMessageDao) {
    val messages: Flow<List<ChatMessageEntity>> = dao.observeAllMessages()

    suspend fun saveMessage(
        isUser: Boolean,
        text: String,
        language: AssistantLanguage,
        modeLabel: String,
        badge: String = ""
    ): Long {
        return dao.insertMessage(
            ChatMessageEntity(
                isUser = isUser,
                text = text,
                languageCode = language.code,
                modeLabel = modeLabel,
                badge = badge
            )
        )
    }

    suspend fun getRecentHistory(limit: Int = 16): List<ChatMessageEntity> {
        return dao.getRecentMessages(limit).reversed()
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }
}
