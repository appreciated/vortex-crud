package com.github.appreciated.vortex_forge.example.jooq;

import com.github.appreciated.vortex_forge.core.config.model.FieldValidator;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.service.VortexContextProvider;
import com.github.appreciated.vortex_forge.core.ui.routes.VortexRoute;
import com.github.appreciated.vortex_forge.jooq.models.tables.records.ProjectsRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.*;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.*;
import com.vaadin.flow.router.Route;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_forge.jooq.models.tables.Projects.PROJECTS;
import static io.github.dr0idbot.vlucide.LucideIcon.FACTORY;

@Route("test/:path?")
public class ExampleJooqVortexRoute extends VortexRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> {

    private final DSLContext dsl;

    public ExampleJooqVortexRoute(
            VortexContextProvider contextProvider,
            DSLContext dsl
    ) {
        super(contextProvider);
        this.dsl = dsl;
    }

    @Override
    protected RouteRenderer<TableRecord<?>, TableField<?, ?>, TableImpl<?>> configuration() {
        JooqDataStore<ProjectsRecord> projectsStore = new JooqDataStore<>(PROJECTS.getRecordType(), dsl);
        var projectsConfig = JooqDataStoreConfig.of(PROJECTS)
                .dataStoreInstance(projectsStore)
                .fields(Map.of(
                        PROJECTS.ID, JooqNumericIdField.builder().build(),
                        PROJECTS.NAME, JooqTextField.builder().required(true).validators(List.of(FieldValidator.maxLength(255))).build(),
                        PROJECTS.DESCRIPTION, JooqTextAreaField.builder().validators(List.of(FieldValidator.maxLength(500))).build(),
                        PROJECTS.START_DATE, JooqDateField.builder().build(),
                        PROJECTS.END_DATE, JooqDateField.builder().build(),
                        PROJECTS.CREATED_AT, JooqDateTimePickerField.builder().moment(true).build(),
                        PROJECTS.UPDATED_AT, JooqDateTimePickerField.builder().moment(true).build()))
                .build();

        return JooqGridRoute.builder()
                .dataStoreConfig(projectsConfig)
                .iconFactory(FACTORY::create)
                .title("route.projects.title-cards")
                .titleField(PROJECTS.NAME)
                .descriptionField(PROJECTS.DESCRIPTION)
                .writeRoles(List.of("manager", "admin"))
                .form(JooqFormRoute.builder()
                        .titleField(PROJECTS.NAME)
                        .fields(List.of(
                                JooqFormElement.of(PROJECTS.NAME, "route.projects.labels.name").build(),
                                JooqFormElement.of(PROJECTS.DESCRIPTION, "route.projects.labels.description").build(),
                                JooqFormElement.of(PROJECTS.START_DATE, "route.projects.labels.start_date").build(),
                                JooqFormElement.of(PROJECTS.END_DATE, "route.projects.labels.end_date").build()
                        ))
                        .build())
                .build();
    }
}
