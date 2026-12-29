package com.grioteproject.ai.conversation.adapter;

import com.grioteproject.ai.conversation.MessageRole;
import com.grioteproject.ai.conversation.domain.Conversation;
import com.grioteproject.ai.conversation.domain.Message;
import com.grioteproject.ai.conversation.port.ConversationStore;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcConversationStore implements ConversationStore {

    private static final String COLUMNS = "id, user_id, title, created_at, updated_at";

    private final JdbcClient jdbc;

    JdbcConversationStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insert(Conversation conversation) {
        jdbc.sql("""
                INSERT INTO ops.conversation (id, user_id, title, created_at, updated_at)
                VALUES (:id, :userId, :title, :createdAt, :updatedAt)""")
                .param("id", conversation.id())
                .param("userId", conversation.ownerId())
                .param("title", conversation.title())
                .param("createdAt", Timestamp.from(conversation.createdAt()))
                .param("updatedAt", Timestamp.from(conversation.updatedAt()))
                .update();
    }

    @Override
    public Optional<Conversation> find(UUID conversationId) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM ops.conversation WHERE id = :id")
                .param("id", conversationId)
                .query(JdbcConversationStore::conversation)
                .optional();
    }

    @Override
    public List<Conversation> listByOwner(UUID ownerId, int limit) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM ops.conversation WHERE user_id = :userId ORDER BY updated_at DESC, id LIMIT :limit")
                .param("userId", ownerId)
                .param("limit", limit)
                .query(JdbcConversationStore::conversation)
                .list();
    }

    @Override
    public List<Message> messages(UUID conversationId) {
        return jdbc.sql("""
                SELECT id, conversation_id, role, content, created_at FROM ops.message
                WHERE conversation_id = :conversationId ORDER BY created_at, id""")
                .param("conversationId", conversationId)
                .query(JdbcConversationStore::message)
                .list();
    }

    @Override
    @Transactional
    public void append(Conversation conversation, Message message) {
        jdbc.sql("""
                INSERT INTO ops.message (id, conversation_id, role, content, created_at)
                VALUES (:id, :conversationId, :role, :content, :createdAt)""")
                .param("id", message.id())
                .param("conversationId", message.conversationId())
                .param("role", message.role().name())
                .param("content", message.content())
                .param("createdAt", Timestamp.from(message.createdAt()))
                .update();
        jdbc.sql("UPDATE ops.conversation SET title = :title, updated_at = :updatedAt WHERE id = :id")
                .param("id", conversation.id())
                .param("title", conversation.title())
                .param("updatedAt", Timestamp.from(conversation.updatedAt()))
                .update();
    }

    @Override
    public void delete(UUID conversationId) {
        jdbc.sql("DELETE FROM ops.conversation WHERE id = :id").param("id", conversationId).update();
    }

    @Override
    public int deleteInactiveBefore(Instant cutoff) {
        // Messages and their traces go with them: ON DELETE CASCADE (V1).
        return jdbc.sql("DELETE FROM ops.conversation WHERE updated_at < :cutoff").param("cutoff", Timestamp.from(cutoff)).update();
    }

    private static Conversation conversation(ResultSet row, int rowNumber) throws SQLException {
        return Conversation.restore(
                row.getObject("id", UUID.class),
                row.getObject("user_id", UUID.class),
                row.getString("title"),
                instant(row, "created_at"),
                instant(row, "updated_at"));
    }

    private static Message message(ResultSet row, int rowNumber) throws SQLException {
        return new Message(
                row.getObject("id", UUID.class),
                row.getObject("conversation_id", UUID.class),
                MessageRole.valueOf(row.getString("role")),
                row.getString("content"),
                instant(row, "created_at"));
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        return row.getTimestamp(column).toInstant();
    }
}
