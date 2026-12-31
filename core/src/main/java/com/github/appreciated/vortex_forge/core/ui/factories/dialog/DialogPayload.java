package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

/**
 * Extensible marker interface for typed payloads passed to {@link VortexDialogFactory}.
 * <p>
 * Built-in implementations include {@link FormDialogPayload} (for editing an entity or pre-filling
 * one or more fields when creating a new entity) and {@link ConnectDialogPayload} (for linking
 * many-to-many associations).
 * <p>
 * Applications can define their own payload types implementing {@code DialogPayload} (for custom
 * {@link VortexDialogFactory} implementations) or {@link EntityDialogPayload} (so the default
 * {@link AbstractFormDialogFactory} applies them automatically to new or edited entities without
 * requiring a custom dialog factory subclass).
 */
public interface DialogPayload {
}
