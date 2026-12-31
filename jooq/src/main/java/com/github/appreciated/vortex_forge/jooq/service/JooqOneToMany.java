package com.github.appreciated.vortex_forge.jooq.service;

import com.github.appreciated.vortex_forge.core.config.model.CollectionConfiguration;
import com.github.appreciated.vortex_forge.core.config.model.OneToMany;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqOneToMany implements OneToMany<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final TableField<?, ?> referenceField;

    public JooqOneToMany(TableField<?, ?> referenceField) {
        this.referenceField = referenceField;
    }

    @Override
    public TableField<?, ?> getReferenceField(CollectionConfiguration<TableRecord<?>, TableField<?, ?>, TableImpl<?>> collectionConfiguration) {
        return referenceField;
    }

}
