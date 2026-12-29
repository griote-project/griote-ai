package com.grioteproject.ai.identity.port;

import java.util.UUID;

/**
 * Maps the subject of the identity provider to Griote AI's own user id. Only that reference is
 * kept: names and emails stay with the identity provider and Griote Platform.
 */
public interface UserDirectory {

    /** Returns the id of the subject, registering it on first sight. */
    UUID idOf(String externalSubject);
}
