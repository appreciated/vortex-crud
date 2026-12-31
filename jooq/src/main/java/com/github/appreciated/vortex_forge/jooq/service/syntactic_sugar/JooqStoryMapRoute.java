package com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.StoryMapRoute;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

public class JooqStoryMapRoute {

    public static StoryMapRoute.StoryMapRouteBuilder<TableRecord<?>, TableField<?, ?>, TableImpl<?>> builder() {
        return StoryMapRoute.builder();
    }
}
