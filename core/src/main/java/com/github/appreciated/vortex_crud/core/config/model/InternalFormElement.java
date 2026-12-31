package com.github.appreciated.vortex_crud.core.config.model;

import java.util.List;

public interface InternalFormElement<FieldType> extends ValidatableConfiguration {

    FieldType field();

    boolean readOnly();

    List<String> readOnlyForRoles();

    String label();

    default String helperText() {
        return null;
    }

    int span();

    /** Renders the column cell with a Vaadin {@code Avatar} beside the resolved text value. */
    default boolean avatar() {
        return false;
    }

    /** Renders only the Vaadin {@code Avatar} (with tooltip) instead of pairing it with text. */
    default boolean avatarOnly() {
        return false;
    }

    /** Optional field on the same entity holding an image key/URL for the column's {@code Avatar}. */
    default FieldType avatarImageField() {
        return null;
    }

    /** Optional {@code VortexCrudResourceProvider} for loading {@link #avatarImageField()} images. */
    default com.github.appreciated.vortex_crud.core.file_provider.VortexCrudResourceProvider avatarResourceProvider() {
        return null;
    }

}
