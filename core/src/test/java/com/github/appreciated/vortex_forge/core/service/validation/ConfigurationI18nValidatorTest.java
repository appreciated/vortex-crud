package com.github.appreciated.vortex_forge.core.service.validation;

import com.github.appreciated.vortex_forge.core.config.model.fields.TextField;
import com.github.appreciated.vortex_forge.core.config.model.FieldValidator;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.config.model.KanbanRoute;
import com.github.appreciated.vortex_forge.core.config.model.RouteRenderer;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.service.TranslationService;
import com.github.appreciated.vortex_forge.core.ui.factories.router_layout.VortexRouterLayoutFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConfigurationI18nValidatorTest {

    private final TranslationService translations = mock(TranslationService.class);
    private final ConfigurationI18nValidator validator = new ConfigurationI18nValidator(translations, new StaticListableBeanFactory().getBeanProvider(VortexRouterLayoutFactory.class));

    @Test
    void reportsCoreTextsOnlyForConfiguredComponents() {
        translate("app.name", "search.caption", "empty.no-items");

        assertEquals(List.of(), validator.validateAndCollectErrors(application(Map.of(), null)));
        assertEquals(List.of("Missing i18n key 'kanban.transition-not-allowed' for locale 'en' in context: core"),
                validator.validateAndCollectErrors(application(Map.of("board", new KanbanRoute<>()), null)));
    }

    @Test
    void reportsSelectOptions() {
        translate("app.name");
        var options = new LinkedHashMap<String, String>(Map.of("OPEN", "status.open"));

        assertEquals(List.of("Missing i18n key 'status.open' for locale 'en' in context: Selects.configs"),
                validator.validateAndCollectErrors(application(Map.of(),
                        Selects.builder().configs(Map.of("status", options)).build())));
    }

    @Test
    void reportsTextsOfValidators() {
        var strategy = new I18nValidationStrategy(translations, List.of(Locale.ENGLISH));
        TextField.builder().validators(List.of(FieldValidator.maxLength(5))).build().validateWith(strategy);

        assertEquals(List.of("Missing i18n key 'validation.max-length' for locale 'en' in context: FieldValidator.key"), strategy.errors());
    }

    private void translate(String... keys) {
        when(translations.getProvidedLocales()).thenReturn(List.of(Locale.ENGLISH));
        when(translations.containsKey(any(), any())).thenAnswer(call -> List.of(keys).contains(call.<String>getArgument(0))
                // Every application shows these
                || call.<String>getArgument(0).startsWith("not-found."));
    }

    private Application<Object, String, Object> application(Map<String, RouteRenderer<?, ?, ?>> routes, Selects selects) {
        return Application.<Object, String, Object>builder().applicationName("app.name").routes(routes).selects(selects).build();
    }
}
