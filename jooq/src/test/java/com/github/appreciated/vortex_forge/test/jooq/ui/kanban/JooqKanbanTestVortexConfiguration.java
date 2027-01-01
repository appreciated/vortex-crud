package com.github.appreciated.vortex_forge.test.jooq.ui.kanban;

import com.vaadin.flow.component.html.Div;
import com.github.appreciated.vortex_forge.core.config.model.*;
import com.github.appreciated.vortex_forge.core.config.model.fields.NumericIdField;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;
import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.service.VortexConfigurationProvider;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.KanbanTasksRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import com.vaadin.flow.component.icon.VaadinIcon;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static com.github.appreciated.vortex_forge.jooq.models.tables.KanbanTasks.KANBAN_TASKS;

@Service
public class JooqKanbanTestVortexConfiguration implements VortexConfigurationProvider<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public JooqKanbanTestVortexConfiguration(DSLContext dsl) {
        this.dsl = dsl;
    }

    private final AtomicInteger updateCalls = new AtomicInteger();

    @Bean
    public AtomicInteger updateCalls() {
        return updateCalls;
    }

    @Override
    public Application<TableRecord<?>, TableField<?, ?>, TableImpl<?>> get() {
        var hooks = DataStoreHooks.<KanbanTasksRecord>builder()
                .beforeUpdate(entity -> updateCalls.incrementAndGet())
                .build();
        JooqDataStore<KanbanTasksRecord> store = new JooqDataStore<>(KANBAN_TASKS.getRecordType(), dsl, hooks);
        var config = JooqDataStoreConfig.of(KANBAN_TASKS)
                        .dataStoreInstance(store)
                        .fields(Map.of(
                                KANBAN_TASKS.ID, NumericIdField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                                KANBAN_TASKS.TITLE, TextField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().build(),
                                KANBAN_TASKS.STATUS, SelectField.<TableRecord<?>, TableField<?, ?>, TableImpl<?>>builder().values("enum-options").build()
                        ))
                        .build();

        FormRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> taskForm = JooqFormRoute.builder()
                .titleField(KANBAN_TASKS.TITLE)
                .fields(List.of(JooqFormElement.of(KANBAN_TASKS.TITLE, "route.tasks.labels.title").build()))
                .build();

        LinkedHashMap<String, String> enumOptions = new LinkedHashMap<>();
        enumOptions.put("a", "enums.option1");
        enumOptions.put("b", "enums.option2");
        enumOptions.put("c", "enums.option3");

        LinkedHashMap<String, RouteRenderer<?, ?, ?>> routes = new LinkedHashMap<>();
        routes.put("tasks", JooqKanbanRoute.builder()
                .iconFactory(VaadinIcon.TASKS::create)
                .dataStoreConfig(config)
                .title("route.open-tasks.title")
                .titleField(KANBAN_TASKS.TITLE)
                .descriptionField(KANBAN_TASKS.DESCRIPTION)
                .details(List.of(JooqFormElement.of(KANBAN_TASKS.STATUS, "relations.labels.name").build(), JooqFormElement.of(KANBAN_TASKS.ROW_INDEX, "relations.labels.related").build()))
                .columnField(KANBAN_TASKS.STATUS)
                .rowIndexField(KANBAN_TASKS.ROW_INDEX)
                .searchField(KANBAN_TASKS.TITLE)
                .form(taskForm)
                .build()
        );

        routes.put("boards", JooqGridRoute.builder()
                .hiddenInMenu(true)
                .dataStoreConfig(config)
                .title("route.tasks.title")
                .titleField(KANBAN_TASKS.TITLE)
                .form(JooqCustomViewFactoryRoute.builder()
                        .dataStoreConfig(config)
                        .title("route.tasks.title")
                        .scopedSidebar(true)
                        .viewFactory(record -> new Div())
                        .form(taskForm)
                        .routes(Map.of("edit", taskForm, "tasks", JooqKanbanRoute.builder()
                                .parentRouteName("boards")
                                .parentRouteField(KANBAN_TASKS.ID)
                                .dataStoreConfig(config)
                                .title("route.open-tasks.title")
                                .titleField(KANBAN_TASKS.TITLE)
                                .columnField(KANBAN_TASKS.STATUS)
                                .build()))
                        .build())
                .build());

        return JooqApplication.builder()
                .applicationName("application.name")
                .i18nBundlePrefix("ui_test_i18n")
                .routes(routes)
                .selects(Selects.builder().configs(Map.of("enum-options", enumOptions)).build())
                .build();
    }
}
