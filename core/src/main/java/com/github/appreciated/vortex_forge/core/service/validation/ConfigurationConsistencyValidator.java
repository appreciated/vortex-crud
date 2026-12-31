package com.github.appreciated.vortex_forge.core.service.validation;

import com.github.appreciated.vortex_forge.core.config.model.Application;
import org.springframework.stereotype.Service;

import java.util.List;

/** Validates select and role references before startup completes. */
@Service
public class ConfigurationConsistencyValidator {

    /**
     * Validates the application configuration.
     *
     * @throws IllegalStateException if the configuration contains references that are
     *                               guaranteed to fail at runtime
     */
    public <ModelClass, FieldType, RepositoryType> void validate(Application<ModelClass, FieldType, RepositoryType> application) {
        var iam = application.identityAndAccessManagement();
        var strategy = new ConsistencyValidationStrategy(application.selects(),
                iam == null ? null : iam.availableRoles(), iam != null);
        application.validateWith(strategy);

        if (iam != null) {
            strategy.validateRole(iam.signUpRole(), "signUpRole", false);
            if (iam.defaultReadRoles() != null) {
                iam.defaultReadRoles().forEach(role -> strategy.validateRole(role, "defaultReadRoles", true));
            }
            if (iam.defaultWriteRoles() != null) {
                iam.defaultWriteRoles().forEach(role -> strategy.validateRole(role, "defaultWriteRoles", true));
            }
        }

        List<String> errors = strategy.errors();
        if (!errors.isEmpty()) {
            throw new IllegalStateException("Invalid vortex-forge configuration ("
                    + errors.size() + " error(s)):\n - "
                    + String.join("\n - ", errors));
        }
    }
}
