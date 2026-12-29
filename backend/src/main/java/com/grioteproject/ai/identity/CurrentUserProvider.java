package com.grioteproject.ai.identity;

/** Who is asking. Every other module reads the user from here, never from a token. */
public interface CurrentUserProvider {

    /** @throws UnauthenticatedException when the request carries no verified identity */
    CurrentUser current();
}
