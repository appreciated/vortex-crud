package com.github.appreciated.vortex_forge.test.jpa.unit;

import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;
import com.github.appreciated.vortex_forge.jpa.service.reflection.JpaReflectionService;
import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.theme.aura.Aura;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import(VortexTransactions.class)
@StyleSheet(Aura.STYLESHEET)
@ColorScheme(ColorScheme.Value.DARK)
@Push
public class TestApplication implements AppShellConfigurator {

    @Bean
    public ReflectionService<String> reflectionService() {
        return new JpaReflectionService();
    }

    public static void main(String[] args) {
        SpringApplication.run(TestApplication.class, args);
    }

}
