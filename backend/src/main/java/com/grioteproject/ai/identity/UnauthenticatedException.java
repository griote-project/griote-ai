package com.grioteproject.ai.identity;

public class UnauthenticatedException extends RuntimeException {

    public UnauthenticatedException() {
        super("no authenticated user");
    }
}
