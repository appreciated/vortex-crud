package com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar;

import com.github.appreciated.vortex_crud.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_crud.core.config.model.GridRoute;
import com.github.appreciated.vortex_crud.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_crud.core.config.model.ListRoute;
import com.github.appreciated.vortex_crud.core.config.model.TreeGridRoute;
import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.JooqNumericIdField;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.JooqTextField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.impl.TableImpl;
import org.jooq.impl.TableRecordImpl;
import org.junit.jupiter.api.Test;
import org.vaadin.stefan.fullcalendar.Entry;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

public class JooqTypedBuilderTest {

    public static class TaskRecord extends TableRecordImpl<TaskRecord> {
        private String status;

        public TaskRecord() {
            super(TaskTable.TASKS);
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }
    }

    public static class TaskTable extends TableImpl<TaskRecord> {
        public static final TaskTable TASKS = new TaskTable();

        public final TableField<TaskRecord, Long> ID = createField(DSL.name("id"), SQLDataType.BIGINT, this);
        public final TableField<TaskRecord, String> TITLE = createField(DSL.name("title"), SQLDataType.VARCHAR, this);
        public final TableField<TaskRecord, String> STATUS = createField(DSL.name("status"), SQLDataType.VARCHAR, this);
        public final TableField<TaskRecord, Long> PARENT_ID = createField(DSL.name("parent_id"), SQLDataType.BIGINT, this);

        private TaskTable() {
            super(DSL.name("tasks"));
        }

        @Override
        public Class<TaskRecord> getRecordType() {
            return TaskRecord.class;
        }
    }

    public static class ProjectRecord extends TableRecordImpl<ProjectRecord> {
        public ProjectRecord() {
            super(ProjectTable.PROJECTS);
        }
    }

    public static class ProjectTable extends TableImpl<ProjectRecord> {
        public static final ProjectTable PROJECTS = new ProjectTable();

        public final TableField<ProjectRecord, Long> ID = createField(DSL.name("id"), SQLDataType.BIGINT, this);
        public final TableField<ProjectRecord, String> NAME = createField(DSL.name("name"), SQLDataType.VARCHAR, this);

        private ProjectTable() {
            super(DSL.name("projects"));
        }

        @Override
        public Class<ProjectRecord> getRecordType() {
            return ProjectRecord.class;
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void buildsTypedDatastoreFormAndRoutesWithConcreteRecordCallbacks() {
        VortexCrudDataStore<TableField<?, ?>, TaskRecord> taskStore = mock(VortexCrudDataStore.class);

        TypedJooqDataStoreConfig<TaskRecord> taskConfig = JooqDataStoreConfig.typed(TaskTable.TASKS)
                .dataStoreInstance(taskStore)
                .field(TaskTable.TASKS.ID, JooqNumericIdField.builder().build())
                .field(TaskTable.TASKS.TITLE, JooqTextField.builder().build())
                .field(TaskTable.TASKS.STATUS, JooqTextField.builder().build())
                .build();

        assertEquals(TaskTable.TASKS, taskConfig.table());
        assertEquals(3, taskConfig.config().fields().size());

        TypedJooqFormRoute<TaskRecord> taskForm = JooqFormRoute.forTable(TaskTable.TASKS)
                .titleField(TaskTable.TASKS.TITLE)
                .field(TaskTable.TASKS.TITLE, "task.title")
                .contextField(TaskTable.TASKS.STATUS, "task.status", b -> b.readOnly(true))
                .editableWhen(task -> !"DONE".equals(task.getStatus()))
                .formValidator((task, reflection) -> {
                    if ("FORBIDDEN".equals(task.getStatus())) {
                        throw HookValidationException.forFieldKey(TaskTable.TASKS.STATUS, "error.forbidden");
                    }
                })
                .build();

        TaskRecord openTask = new TaskRecord();
        openTask.setStatus("OPEN");
        TaskRecord doneTask = new TaskRecord();
        doneTask.setStatus("DONE");
        TaskRecord forbiddenTask = new TaskRecord();
        forbiddenTask.setStatus("FORBIDDEN");

        assertFalse(taskForm.route().forRecord(openTask).readOnly());
        assertTrue(taskForm.route().forRecord(doneTask).readOnly());
        ReflectionService<TableField<?, ?>> reflection = mock(ReflectionService.class);
        assertThrows(HookValidationException.class,
                () -> taskForm.route().formValidators().get(0).validate(forbiddenTask, reflection));

        ListRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> listRoute = JooqListRoute.forTable(TaskTable.TASKS)
                .dataStoreConfig(taskConfig)
                .title("tasks.title")
                .searchField(TaskTable.TASKS.TITLE)
                .column(TaskTable.TASKS.TITLE, "task.title")
                .filterableColumn(TaskTable.TASKS.STATUS)
                .form(taskForm)
                .build();
        assertSame(taskConfig.config(), listRoute.dataStoreConfig());
        assertEquals(1, listRoute.columns().size());
        assertEquals(List.of(TaskTable.TASKS.STATUS), listRoute.filterableColumns());

        GridRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> gridRoute = JooqGridRoute.forTable(TaskTable.TASKS)
                .dataStoreConfig(taskConfig)
                .title("tasks.grid")
                .titleField(TaskTable.TASKS.TITLE)
                .searchField(TaskTable.TASKS.TITLE)
                .form(taskForm)
                .build();
        assertEquals(TaskTable.TASKS.TITLE, gridRoute.titleField());

        KanbanRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> kanbanRoute = JooqKanbanRoute.forTable(TaskTable.TASKS)
                .dataStoreConfig(taskConfig)
                .title("tasks.kanban")
                .titleField(TaskTable.TASKS.TITLE)
                .columnField(TaskTable.TASKS.STATUS)
                .form(taskForm)
                .build();
        assertEquals(TaskTable.TASKS.STATUS, kanbanRoute.columnField());

        AtomicBoolean customizerCalled = new AtomicBoolean(false);
        CalendarRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> calendarRoute = JooqCalendarRoute.forTable(TaskTable.TASKS)
                .dataStoreConfig(taskConfig)
                .title("tasks.calendar")
                .titleField(TaskTable.TASKS.TITLE)
                .startDateField(TaskTable.TASKS.TITLE)
                .entryCustomizer((entry, task, r) -> {
                    assertEquals("OPEN", task.getStatus());
                    customizerCalled.set(true);
                })
                .form(taskForm)
                .build();
        assertNotNull(calendarRoute.entryCustomizer());
        calendarRoute.entryCustomizer().customize(mock(Entry.class), openTask, reflection);
        assertTrue(customizerCalled.get());

        TreeGridRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> treeRoute = JooqTreeGridRoute.forTable(TaskTable.TASKS)
                .dataStoreConfig(taskConfig)
                .title("tasks.tree")
                .parentField(TaskTable.TASKS.PARENT_ID)
                .column(TaskTable.TASKS.TITLE, "task.title")
                .form(taskForm)
                .build();
        assertEquals(TaskTable.TASKS.PARENT_ID, treeRoute.parentField());
    }

    @Test
    void validTypedSnippetCompiles() throws Exception {
        String source = """
                import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.*;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqTypedBuilderTest.*;
                import org.jooq.TableField;

                public class ValidSnippet {
                    void wire(VortexCrudDataStore<TableField<?, ?>, TaskRecord> store) {
                        var cfg = JooqDataStoreConfig.typed(TaskTable.TASKS)
                                .dataStoreInstance(store)
                                .field(TaskTable.TASKS.TITLE, JooqTextField.builder().build())
                                .build();
                        var form = JooqFormRoute.forTable(TaskTable.TASKS)
                                .titleField(TaskTable.TASKS.TITLE)
                                .field(TaskTable.TASKS.TITLE, "title")
                                .editableWhen(t -> !"DONE".equals(t.getStatus()))
                                .build();
                        JooqListRoute.forTable(TaskTable.TASKS)
                                .dataStoreConfig(cfg)
                                .title("tasks")
                                .searchField(TaskTable.TASKS.TITLE)
                                .column(TaskTable.TASKS.TITLE, "title")
                                .form(form)
                                .build();
                    }
                }
                """;
        List<String> errors = compile("ValidSnippet", source);
        assertTrue(errors.isEmpty(), () -> "Expected valid snippet to compile, got: " + errors);
    }

    @Test
    void mismatchedDataStoreInDataStoreConfigFailsToCompile() throws Exception {
        String source = """
                import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqTypedBuilderTest.*;
                import org.jooq.TableField;

                public class WrongStoreInDataStore {
                    void wire(VortexCrudDataStore<TableField<ProjectRecord, ?>, ProjectRecord> projectStore) {
                        JooqDataStoreConfig.typed(TaskTable.TASKS)
                                .dataStoreInstance(projectStore);
                    }
                }
                """;
        List<String> errors = compile("WrongStoreInDataStore", source);
        assertFalse(errors.isEmpty(), "Expected mismatched ProjectRecord datastore on TASKS config to fail compilation");
    }

    @Test
    void crossTableFieldInDataStoreConfigFailsToCompile() throws Exception {
        String source = """
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.fields.*;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqTypedBuilderTest.*;

                public class WrongFieldInDataStore {
                    void wire() {
                        JooqDataStoreConfig.typed(TaskTable.TASKS)
                                .field(ProjectTable.PROJECTS.NAME, JooqTextField.builder().build());
                    }
                }
                """;
        List<String> errors = compile("WrongFieldInDataStore", source);
        assertFalse(errors.isEmpty(), "Expected cross-table field in DataStoreConfig to fail compilation");
    }

    @Test
    void crossTableFieldInFormFailsToCompile() throws Exception {
        String source = """
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqTypedBuilderTest.*;

                public class WrongFieldInForm {
                    void wire() {
                        JooqFormRoute.forTable(TaskTable.TASKS)
                                .field(ProjectTable.PROJECTS.NAME, "name");
                    }
                }
                """;
        List<String> errors = compile("WrongFieldInForm", source);
        assertFalse(errors.isEmpty(), "Expected cross-table field in FormRoute to fail compilation");
    }

    @Test
    void mismatchedFormOnListRouteFailsToCompile() throws Exception {
        String source = """
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqTypedBuilderTest.*;

                public class MismatchedForm {
                    void wire(TypedJooqDataStoreConfig<TaskRecord> taskCfg, TypedJooqFormRoute<ProjectRecord> projectForm) {
                        JooqListRoute.forTable(TaskTable.TASKS)
                                .dataStoreConfig(taskCfg)
                                .title("tasks")
                                .column(TaskTable.TASKS.TITLE, "title")
                                .form(projectForm)
                                .build();
                    }
                }
                """;
        List<String> errors = compile("MismatchedForm", source);
        assertFalse(errors.isEmpty(), "Expected mismatched TypedJooqFormRoute<ProjectRecord> on TASKS list route to fail compilation");
    }

    @Test
    void crossTableColumnOnListRouteFailsToCompile() throws Exception {
        String source = """
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqTypedBuilderTest.*;

                public class WrongColumn {
                    void wire() {
                        JooqListRoute.forTable(TaskTable.TASKS)
                                .column(ProjectTable.PROJECTS.NAME, "name");
                    }
                }
                """;
        List<String> errors = compile("WrongColumn", source);
        assertFalse(errors.isEmpty(), "Expected cross-table column on ListRoute to fail compilation");
    }

    private static List<String> compile(String className, String source) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "JDK JavaCompiler must be available");
        Path outDir = Files.createTempDirectory("jooq-typed-compile");
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        SimpleJavaFileObject fileObject = new SimpleJavaFileObject(
                URI.create("string:///" + className + ".java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return source;
            }
        };
        List<String> options = List.of(
                "-classpath", System.getProperty("java.class.path"),
                "-d", outDir.toString()
        );
        try (var fileManager = compiler.getStandardFileManager(diagnostics, null, null)) {
            compiler.getTask(null, fileManager, diagnostics, options, null, List.of(fileObject)).call();
        }
        return diagnostics.getDiagnostics().stream()
                .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
                .map(d -> d.getMessage(null))
                .toList();
    }
}
