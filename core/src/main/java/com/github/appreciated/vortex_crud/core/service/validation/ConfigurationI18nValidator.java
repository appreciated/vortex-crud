package com.github.appreciated.vortex_crud.core.service.validation;

import com.github.appreciated.vortex_crud.core.config.model.Application;
import com.github.appreciated.vortex_crud.core.service.TranslationService;
import com.github.appreciated.vortex_crud.core.ui.factories.router_layout.VortexCrudRouterLayoutFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

/**
 * Validates i18n key configuration at application startup.
 * Uses I18nValidationStrategy to check that all i18n keys exist in translation bundles.
 */
@Service
public class ConfigurationI18nValidator {

    private static final Logger LOGGER = LoggerFactory.getLogger(ConfigurationI18nValidator.class);
    private final TranslationService translationService;
    private final ObjectProvider<VortexCrudRouterLayoutFactory> layoutFactory;

    public ConfigurationI18nValidator(TranslationService translationService, ObjectProvider<VortexCrudRouterLayoutFactory> layoutFactory) {
        this.translationService = translationService;
        this.layoutFactory = layoutFactory;
    }

    public <ModelClass, FieldType, RepositoryType> void validate(Application<ModelClass, FieldType, RepositoryType> application) {
        validateAndCollectErrors(application).forEach(LOGGER::warn);
    }

    /** Returns the missing texts, so that a smoke test can fail on them. */
    public <ModelClass, FieldType, RepositoryType> List<String> validateAndCollectErrors(Application<ModelClass, FieldType, RepositoryType> application) {
        List<Locale> locales = translationService.getProvidedLocales();
        if (locales.isEmpty()) {
            return List.of("No supported locales found for bundle '%s'".formatted(application.i18nBundlePrefix()));
        }
        I18nValidationStrategy strategy = new I18nValidationStrategy(translationService, locales);
        application.validateWith(strategy);
        layoutFactory.ifAvailable(factory -> strategy.validateUsedKeys(factory.getClass()));
        return strategy.errors();
    }
}
