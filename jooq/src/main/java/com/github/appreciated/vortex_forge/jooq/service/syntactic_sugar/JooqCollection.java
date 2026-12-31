package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.Collection;
import com.github.appreciated.vortex_forge.core.ui.factories.dialog.VortexDialogFactory;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;


public class JooqCollection {
    public static Collection.CollectionBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return Collection.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder();
    }
}
