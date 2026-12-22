package com.example.data.repository

import com.example.data.local.ChatDao
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import kotlinx.coroutines.flow.Flow

class ChatHistoryRepository(private val chatDao: ChatDao) {
    val conversations: Flow<List<ConversationEntity>> = chatDao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<MessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: Long): List<MessageEntity> =
        chatDao.getMessagesOnce(conversationId)

    suspend fun getConversation(id: Long): ConversationEntity? =
        chatDao.getConversationById(id)

    suspend fun createConversation(title: String, personaId: String): Long {
        val now = System.currentTimeMillis()
        return chatDao.insertConversation(
            ConversationEntity(
                title = title,
                personaId = personaId,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateTitle(conversationId: Long, title: String) {
        chatDao.updateConversationTitle(conversationId, title, System.currentTimeMillis())
    }

    suspend fun updatePersona(conversationId: Long, personaId: String) {
        chatDao.updateConversationPersona(conversationId, personaId, System.currentTimeMillis())
    }

    suspend fun touchConversation(conversationId: Long) {
        chatDao.touchConversation(conversationId, System.currentTimeMillis())
    }

    suspend fun deleteConversation(conversationId: Long) {
        chatDao.deleteConversationById(conversationId)
    }

    suspend fun clearAll() {
        chatDao.clearAllConversations()
    }

    suspend fun addMessage(
        conversationId: Long,
        role: String,
        text: String,
        personaId: String,
        hasImage: Boolean = false,
        isError: Boolean = false
    ): Long {
        val id = chatDao.insertMessage(
            MessageEntity(
                conversationId = conversationId,
                role = role,
                text = text,
                personaId = personaId,
                timestamp = System.currentTimeMillis(),
                hasImage = hasImage,
                isError = isError
            )
        )
        chatDao.touchConversation(conversationId, System.currentTimeMillis())
        return id
    }

    suspend fun updateMessage(id: Long, text: String, isError: Boolean = false) {
        chatDao.updateMessage(id, text, isError)
    }

    suspend fun deleteMessage(id: Long) {
        chatDao.deleteMessageById(id)
    }
}
