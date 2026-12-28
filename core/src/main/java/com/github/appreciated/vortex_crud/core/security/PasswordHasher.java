package com.github.appreciated.vortex_crud.core.security;

/** Hashes the passwords that users enter in forms. Provided by the security module. */
@FunctionalInterface
public interface PasswordHasher {
    String hash(String password);
}
