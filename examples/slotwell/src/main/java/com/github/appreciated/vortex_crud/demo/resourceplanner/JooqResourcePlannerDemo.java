package com.github.appreciated.vortex_crud.demo.resourceplanner;

import com.vaadin.flow.component.dependency.JsModule;
import com.vaadin.flow.component.dependency.NpmPackage;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.component.page.Inline;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.theme.aura.Aura;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@NpmPackage(value = "@fontsource-variable/dm-sans", version = "5.3.1")
@JsModule("@fontsource-variable/dm-sans")
@StyleSheet(Aura.STYLESHEET)
@StyleSheet("VAADIN/branding/slotwell.css")
@ColorScheme(ColorScheme.Value.DARK)
@Push
public class JooqResourcePlannerDemo implements AppShellConfigurator {

    public static void main(String[] args) {
        SpringApplication.run(JooqResourcePlannerDemo.class, args);
    }

    @Override
    public void configurePage(AppShellSettings settings) {
        settings.addFavIcon("icon", "VAADIN/branding/logo.png", "192x192");
        settings.addInlineWithContents("html{--aura-app-layout-inset: 0.9rem;}", Inline.Wrapping.STYLESHEET);
    }
}
