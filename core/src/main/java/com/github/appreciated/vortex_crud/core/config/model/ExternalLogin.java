package com.github.appreciated.vortex_crud.core.config.model;

import java.util.Map;

/**
 * Users sign in elsewhere, for example with OpenID Connect, and every sign-in stores their current roles.
 * The application still has a user table, because permissions and other records refer to its users.
 *
 * @param idField    holds the permanent ID of the user at the provider, by which users are found again
 * @param rolesField holds the roles of the last sign-in, separated by commas. They count in addition to roles assigned locally
 * @param userFields further fields of new users with the claims that fill them, such as {@code given_name}
 */
public record ExternalLogin<FieldType>(FieldType idField, FieldType rolesField, Map<FieldType, String> userFields) {
}
