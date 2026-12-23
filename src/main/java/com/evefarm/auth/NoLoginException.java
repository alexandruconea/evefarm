package com.evefarm.auth;

public final class NoLoginException extends IllegalStateException {

    NoLoginException(long characterId) {
        super("No stored token for character " + characterId);
    }
}
