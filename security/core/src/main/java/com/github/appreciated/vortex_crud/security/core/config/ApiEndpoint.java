package com.github.appreciated.vortex_crud.security.core.config;

/**
 * Path that an API module serves. Clients sign in there with every request instead of
 * through the login view.
 */
public record ApiEndpoint(String pathPattern) {
}
