package com.github.appreciated.vortex_forge.core.config.model.fields;

import java.util.List;

/**
 * An own search for the input of a reference, for example with a ranking that only one database offers. It returns
 * IDs, and the datastore reads the records. Records the user may not see are left out that way, but the search should
 * skip them as well, because they would leave gaps in the pages.
 */
@FunctionalInterface
public interface ReferenceSearch {

    /**
     * @param text what the user typed, never blank
     * @return IDs of the matching records, the best ones first
     */
    List<?> findIds(String text, int offset, int limit);
}
