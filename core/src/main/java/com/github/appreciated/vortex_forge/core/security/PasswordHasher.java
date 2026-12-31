package com.github.appreciated.vortex_forge.core.security;

/** Hashes the passwords that users enter in forms. Provided by the security module. */
@FunctionalInterface
public interface PasswordHasher {
    String hash(String password);
}
