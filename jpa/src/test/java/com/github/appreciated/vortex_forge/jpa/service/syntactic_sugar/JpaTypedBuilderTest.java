package com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar;

import com.github.appreciated.vortex_forge.core.config.model.CalendarRoute;
import com.github.appreciated.vortex_forge.core.config.model.GridRoute;
import com.github.appreciated.vortex_forge.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_forge.core.config.model.ListRoute;
import com.github.appreciated.vortex_forge.core.config.model.TreeGridRoute;
import com.github.appreciated.vortex_forge.core.entity.data_store.HookValidationException;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.jpa.service.config.JpaRepositoryDataStore;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.JpaRepository;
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
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

public class JpaTypedBuilderTest {

    public static class TaskEntity {
        private String status;

        public TaskEntity(String status) {
            this.status = status;
        }

        public String getStatus() {
            return status;
        }
    }

    public static class ProjectEntity {
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void buildsTypedDatastoreFormAndRoutesWithConcreteEntityCallbacks() {
        JpaRepository<TaskEntity, Long> repo = mock(JpaRepository.class);
        JpaRepositoryDataStore<TaskEntity> store = mock(JpaRepositoryDataStore.class);

        TypedJpaDataStoreConfig<TaskEntity> taskConfig = JpaDataStoreConfig.typed(TaskEntity.class, repo, store)
                .fields(Map.of())
                .build();

        assertEquals(TaskEntity.class, taskConfig.entityType());

        TypedJpaFormRoute<TaskEntity> taskForm = JpaFormRoute.forEntity(TaskEntity.class)
                .titleField("title")
                .field("title", "task.title")
                .contextField("status", "task.status", b -> b.readOnly(true))
                .editableWhen(task -> !"DONE".equals(task.getStatus()))
                .formValidator((task, reflection) -> {
                    if ("FORBIDDEN".equals(task.getStatus())) {
                        throw HookValidationException.forFieldKey("status", "error.forbidden");
                    }
                })
                .build();

        TaskEntity openTask = new TaskEntity("OPEN");
        TaskEntity doneTask = new TaskEntity("DONE");
        TaskEntity forbiddenTask = new TaskEntity("FORBIDDEN");

        // At runtime, FormRouteFactory passes the entity instance to editableWhen / formValidator
        assertFalse(((com.github.appreciated.vortex_forge.core.config.model.FormRoute) taskForm.route()).forRecord(openTask).readOnly());
        assertTrue(((com.github.appreciated.vortex_forge.core.config.model.FormRoute) taskForm.route()).forRecord(doneTask).readOnly());
        ReflectionService<String> reflection = mock(ReflectionService.class);
        assertThrows(HookValidationException.class,
                () -> ((com.github.appreciated.vortex_forge.core.config.model.FormValidator) taskForm.route().formValidators().get(0))
                        .validate(forbiddenTask, reflection));

        ListRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> listRoute = JpaListRoute.forEntity(TaskEntity.class)
                .dataStoreConfig(taskConfig)
                .title("tasks.title")
                .searchField("title")
                .column("title", "task.title")
                .filterableColumn("status")
                .form(taskForm)
                .build();
        assertSame(taskConfig.config(), listRoute.dataStoreConfig());
        assertEquals(List.of("status"), listRoute.filterableColumns());

        GridRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> gridRoute = JpaGridRoute.forEntity(TaskEntity.class)
                .dataStoreConfig(taskConfig)
                .title("tasks.grid")
                .titleField("title")
                .form(taskForm)
                .build();
        assertEquals("title", gridRoute.titleField());

        KanbanRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> kanbanRoute = JpaKanbanRoute.forEntity(TaskEntity.class)
                .dataStoreConfig(taskConfig)
                .title("tasks.kanban")
                .titleField("title")
                .columnField("status")
                .form(taskForm)
                .build();
        assertEquals("status", kanbanRoute.columnField());

        AtomicBoolean customizerCalled = new AtomicBoolean(false);
        CalendarRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> calendarRoute = JpaCalendarRoute.forEntity(TaskEntity.class)
                .dataStoreConfig(taskConfig)
                .title("tasks.calendar")
                .titleField("title")
                .startDateField("start")
                .entryCustomizer((entry, task, r) -> {
                    assertEquals("OPEN", task.getStatus());
                    customizerCalled.set(true);
                })
                .form(taskForm)
                .build();
        ((CalendarRoute.EntryCustomizer) calendarRoute.entryCustomizer()).customize(mock(Entry.class), openTask, reflection);
        assertTrue(customizerCalled.get());

        TreeGridRoute<JpaRepository<?, ?>, String, JpaRepository<?, ?>> treeRoute = JpaTreeGridRoute.forEntity(TaskEntity.class)
                .dataStoreConfig(taskConfig)
                .title("tasks.tree")
                .parentField("parentId")
                .column("title", "task.title")
                .form(taskForm)
                .build();
        assertEquals("parentId", treeRoute.parentField());
    }

    @Test
    void validTypedSnippetCompiles() throws Exception {
        String source = """
                import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaTypedBuilderTest.*;

                public class ValidJpaSnippet {
                    void wire(TypedJpaDataStoreConfig<TaskEntity> cfg) {
                        var form = JpaFormRoute.forEntity(TaskEntity.class)
                                .titleField("title")
                                .field("title", "title")
                                .editableWhen(t -> !"DONE".equals(t.getStatus()))
                                .build();
                        JpaListRoute.forEntity(TaskEntity.class)
                                .dataStoreConfig(cfg)
                                .title("tasks")
                                .column("title", "title")
                                .form(form)
                                .build();
                    }
                }
                """;
        List<String> errors = compile("ValidJpaSnippet", source);
        assertTrue(errors.isEmpty(), () -> "Expected valid snippet to compile, got: " + errors);
    }

    @Test
    void mismatchedFormOnListRouteFailsToCompile() throws Exception {
        String source = """
                import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaTypedBuilderTest.*;

                public class MismatchedJpaForm {
                    void wire(TypedJpaDataStoreConfig<TaskEntity> taskCfg, TypedJpaFormRoute<ProjectEntity> projectForm) {
                        JpaListRoute.forEntity(TaskEntity.class)
                                .dataStoreConfig(taskCfg)
                                .title("tasks")
                                .column("title", "title")
                                .form(projectForm)
                                .build();
                    }
                }
                """;
        List<String> errors = compile("MismatchedJpaForm", source);
        assertFalse(errors.isEmpty(), "Expected mismatched TypedJpaFormRoute<ProjectEntity> on TaskEntity list route to fail compilation");
    }

    @Test
    void mismatchedDataStoreOnGridRouteFailsToCompile() throws Exception {
        String source = """
                import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.*;
                import com.github.appreciated.vortex_forge.jpa.service.syntactic_sugar.JpaTypedBuilderTest.*;

                public class MismatchedJpaDataStore {
                    void wire(TypedJpaDataStoreConfig<ProjectEntity> projectCfg) {
                        JpaGridRoute.forEntity(TaskEntity.class)
                                .dataStoreConfig(projectCfg)
                                .title("tasks")
                                .titleField("title")
                                .build();
                    }
                }
                """;
        List<String> errors = compile("MismatchedJpaDataStore", source);
        assertFalse(errors.isEmpty(), "Expected mismatched TypedJpaDataStoreConfig<ProjectEntity> on TaskEntity grid route to fail compilation");
    }

    private static List<String> compile(String className, String source) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "JDK JavaCompiler must be available");
        Path outDir = Files.createTempDirectory("jpa-typed-compile");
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
