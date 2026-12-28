package com.github.appreciated.vortex_crud.core.security;

/**
 * Path that an API module serves. The security module lets clients sign in there with every request instead of
 * through the login view.
 */
public record ApiEndpoint(String pathPattern) {
}
