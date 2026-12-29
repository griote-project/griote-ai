package com.grioteproject.ai.integration.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.grioteproject.ai.integration.CanonicalWork;
import com.grioteproject.ai.integration.WorkChange;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFolderConnectorTest {

    @TempDir
    Path root;

    Path folder;

    LocalFolderConnector connector;

    @BeforeEach
    void works() throws IOException {
        folder = Files.createDirectory(root.resolve("corpus"));
        Files.writeString(folder.resolve("fraude-mobile-money.md"), """
                ---
                title: Détection de fraude au mobile money
                authors: A. Auteur; B. Autrice
                discipline: Informatique
                license: CC-BY-4.0
                url: https://example.org/fraude
                ---
                # Introduction

                Le corps du travail.
                """);
        Files.writeString(folder.resolve("brouillon.md"), "---\ntitle: Brouillon\nstatus: DRAFT\n---\nPas encore publié.\n");
        Files.writeString(folder.resolve("notes.txt"), "ignoré : pas du Markdown");
        Files.writeString(root.resolve("dehors.md"), "---\ntitle: Hors du dossier\n---\nSecret.\n");
        connector = new LocalFolderConnector(folder);
    }

    @Test
    @DisplayName("lists every Markdown work as updated, on a single page")
    void listsWorks() {
        var page = connector.listChanges(null, null);

        assertThat(page.changes()).extracting(WorkChange::sourceRef).containsExactly("local:brouillon", "local:fraude-mobile-money");
        assertThat(page.changes()).extracting(WorkChange::kind).containsOnly(WorkChange.Kind.UPDATED);
        assertThat(page.nextCursor()).isNull();
        assertThat(connector.listChanges(Instant.now().plusSeconds(60), null).changes()).isEmpty();
    }

    @Test
    @DisplayName("reads the metadata header and serves the body without it")
    void readsWork() throws IOException {
        CanonicalWork work = connector.fetchMetadata("local:fraude-mobile-money").orElseThrow();

        assertThat(work.title()).isEqualTo("Détection de fraude au mobile money");
        assertThat(work.authors()).containsExactly("A. Auteur", "B. Autrice");
        assertThat(work.license()).isEqualTo("CC-BY-4.0");
        assertThat(work.url()).isEqualTo("https://example.org/fraude");
        assertThat(work.published()).isTrue();
        assertThat(work.files()).singleElement().satisfies(file -> assertThat(file.mediaType()).isEqualTo("text/markdown"));
        try (InputStream body = connector.fetchContent("local:fraude-mobile-money", "body")) {
            assertThat(new String(body.readAllBytes(), StandardCharsets.UTF_8)).startsWith("# Introduction").doesNotContain("title:");
        }
    }

    @Test
    @DisplayName("lets only published works be cited")
    void accessFollowsStatus() {
        assertThat(connector.isAccessible("alice", "local:fraude-mobile-money")).isTrue();
        assertThat(connector.isAccessible("alice", "local:brouillon")).isFalse();
        assertThat(connector.isAccessible("alice", "local:inconnu")).isFalse();
    }

    @Test
    @DisplayName("never resolves a reference outside its folder")
    void staysInFolder() {
        assertThat(connector.fetchMetadata("local:../dehors")).isEmpty();
        assertThat(connector.fetchMetadata("local:/etc/passwd")).isEmpty();
        assertThat(connector.fetchMetadata("griote:fraude-mobile-money")).isEmpty();
        assertThatThrownBy(() -> connector.fetchContent("local:../dehors", "body")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("refuses to start on a folder that does not exist")
    void requiresFolder() {
        assertThatThrownBy(() -> new LocalFolderConnector(folder.resolve("absent"))).isInstanceOf(IllegalStateException.class);
    }
}
