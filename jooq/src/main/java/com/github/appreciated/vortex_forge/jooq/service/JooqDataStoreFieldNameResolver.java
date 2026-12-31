package com.github.appreciated.vortex_forge.jooq.service;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexDataStoreFieldNameResolver;
import org.jooq.TableField;
import org.springframework.stereotype.Service;

@Service
public class JooqDataStoreFieldNameResolver implements VortexDataStoreFieldNameResolver<TableField<?, ?>> {

    @Override
    public String getKeyForFieldType(TableField<?, ?> tableField) {
        return tableField.getName();
    }

}
