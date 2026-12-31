package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.ApiResource;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public final class JooqApiResource {

    private JooqApiResource() {
    }

    public static ApiResource.ApiResourceBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return ApiResource.builder();
    }
}
