package com.github.appreciated.vortex_forge.core.service.validation;

import java.util.List;
import com.github.appreciated.vortex_forge.core.config.model.Application;
import com.github.appreciated.vortex_forge.core.entity.reflection.FieldTypeValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Validates field configurations to catch common errors at startup.
 * This helps detect misconfigurations early rather than encountering runtime errors.
 * Uses FieldValidationStrategy to check ReferenceField configurations and field type compatibility.
 */
@Service
public class ConfigurationFieldValidator {

    private final FieldTypeValidator<?> fieldTypeValidator;

    public ConfigurationFieldValidator() {
        this(null);
    }

    @Autowired
    public ConfigurationFieldValidator(@Autowired(required = false) FieldTypeValidator<?> fieldTypeValidator) {
        this.fieldTypeValidator = fieldTypeValidator;
    }

    /**
     * Validates all field configurations in the application.
     *
     * @param application The application configuration to validate
     * @param <ModelClass> The model class type
     * @param <FieldType> The field type
     * @param <RepositoryType> The repository type
     * @throws IllegalStateException if a page or form would fail when it is opened
     */
    public <ModelClass, FieldType, RepositoryType> void validate(Application<ModelClass, FieldType, RepositoryType> application) {
        List<String> errors = validateAndCollectErrors(application);
        if (!errors.isEmpty()) {
            throw new IllegalStateException("Invalid fields in the vortex-forge configuration (" + errors.size() + " error(s)):\n - "
                    + String.join("\n - ", errors));
        }
    }

    public <ModelClass, FieldType, RepositoryType> List<String> validateAndCollectErrors(Application<ModelClass, FieldType, RepositoryType> application) {
        FieldValidationStrategy strategy = new FieldValidationStrategy(fieldTypeValidator);
        application.validateWith(strategy);
        return strategy.errors();
    }
}
