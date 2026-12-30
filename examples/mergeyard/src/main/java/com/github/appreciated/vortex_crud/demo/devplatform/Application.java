package com.github.appreciated.vortex_crud.demo.devplatform;

import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.component.page.Inline;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.server.AppShellSettings;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import com.vaadin.flow.theme.aura.Aura;
import org.springframework.boot.CommandLineRunner;
import org.jooq.DSLContext;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.REPOSITORY;

@SpringBootApplication
@NpmPackage(value = "@fontsource-variable/inter", version = "5.3.2")
@NpmPackage(value = "@fontsource-variable/jetbrains-mono", version = "5.3.1")
@JsModule("@fontsource-variable/inter")
@JsModule("@fontsource-variable/jetbrains-mono")
@StyleSheet(Aura.STYLESHEET)
@StyleSheet("VAADIN/branding/mergeyard.css")
@ColorScheme(ColorScheme.Value.DARK)
@Push
public class Application implements AppShellConfigurator {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

    @Bean
    public CommandLineRunner init(GitService gitService, DSLContext dsl) {
        return args -> {
            Integer demoRepository = dsl.fetchValue(REPOSITORY.ID, REPOSITORY.SLUG.eq("demo-repo"));
            if (demoRepository != null) {
                gitService.initRepository(demoRepository);
            }
        };
    }

    @Override
    public void configurePage(AppShellSettings settings) {
        settings.addFavIcon("icon", "VAADIN/branding/logo.png", "192x192");
        settings.addInlineWithContents("html{--aura-app-layout-inset: 0.9rem;}", Inline.Wrapping.STYLESHEET);
    }
}
