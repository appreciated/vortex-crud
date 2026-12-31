package com.github.appreciated.vortex_forge.core.config.model;

import java.time.Duration;
import java.util.Map;

/**
 * Users sign in elsewhere, for example with OpenID Connect, and every sign-in stores their current roles.
 * The application still has a user table, because permissions and other records refer to its users.
 *
 * @param idField    holds the permanent ID of the user at the provider, by which users are found again
 * @param rolesField holds the roles of the last sign-in, separated by commas. They count in addition to roles assigned locally
 * @param lastSignInField   holds the time of the last sign-in as {@link java.time.LocalDateTime}
 * @param apiAccessDuration how long users can use the API after a sign-in. The provider doesn't tell the application when
 *                          somebody leaves, so only a recent sign-in proves that the account still exists
 * @param userFields further fields of new users with the claims that fill them, such as {@code given_name}
 */
public record ExternalLogin<FieldType>(FieldType idField, FieldType rolesField, FieldType lastSignInField, Duration apiAccessDuration,
                                       Map<FieldType, String> userFields) {
}
