package com.grioteproject.ai.identity.adapter;

import com.grioteproject.ai.identity.port.UserDirectory;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUserDirectory implements UserDirectory {

    private final JdbcClient jdbc;

    JdbcUserDirectory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public UUID idOf(String externalSubject) {
        // Read first: every request resolves its user, and almost every user already exists.
        return find(externalSubject).orElseGet(() -> {
            jdbc.sql("""
                    INSERT INTO ops.user_ref (id, external_subject) VALUES (:id, :subject)
                    ON CONFLICT (external_subject) DO NOTHING""")
                    .param("id", UUID.randomUUID())
                    .param("subject", externalSubject)
                    .update();
            return find(externalSubject).orElseThrow();
        });
    }

    private Optional<UUID> find(String externalSubject) {
        return jdbc.sql("SELECT id FROM ops.user_ref WHERE external_subject = :subject")
                .param("subject", externalSubject)
                .query(UUID.class)
                .optional();
    }
}
