package com.github.appreciated.vortex_forge.core.entity.data_store;

import java.util.Collection;
import java.util.function.Consumer;

/** For datastores that keep deleted records. */
public final class TrashSupport {

    private TrashSupport() {
    }

    /**
     * Deletes the records one by one. A record that can't be deleted, for example because others still refer to it,
     * doesn't keep the rest from being deleted. Its error is thrown in the end.
     *
     * @return how many records were deleted
     */
    public static int deleteEach(Collection<?> ids, Consumer<Object> delete) {
        RuntimeException failure = null;
        for (Object id : ids) {
            try {
                delete.accept(id);
            } catch (RuntimeException e) {
                if (failure == null) {
                    failure = e;
                } else {
                    failure.addSuppressed(e);
                }
            }
        }
        if (failure != null) {
            throw failure;
        }
        return ids.size();
    }
}
