package com.github.appreciated.vortex_forge.core.ui.factories.dialog;

import jakarta.annotation.Nullable;

/**
 * Standard {@link DialogPayload} for many-to-many connection dialogs ({@link ConnectDialogFactory}).
 *
 * @param entityId        the ID of the source entity whose associations are being managed
 * @param foreignKeyValue the foreign key value written into the associative join table
 * @param foreignKeyField the foreign key field in the associative join table
 * @param <FieldType>     the field identifier type
 */
public record ConnectDialogPayload<FieldType>(
        @Nullable Object entityId,
        @Nullable Object foreignKeyValue,
        @Nullable FieldType foreignKeyField
) implements DialogPayload {
}
