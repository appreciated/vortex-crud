package com.github.appreciated.vortex_forge.core.service.validation;

import com.github.appreciated.vortex_forge.core.config.model.Roles;
import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.core.config.model.fields.MultiSelectValueField;
import com.github.appreciated.vortex_forge.core.config.model.fields.SelectField;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Collects invalid references to select configurations and declared roles. */
public class ConsistencyValidationStrategy implements ValidationStrategy {

    private static final Set<String> ROLE_FIELD_NAMES =
            Set.of("writeRoles", "readOnlyRoles", "readOnlyForRoles");

    private final Set<String> knownSelectKeys;
    private final Set<String> declaredRoles;
    private final Set<String> contextualRoles;
    private final boolean validateRoles;

    private final Set<String> errors = new LinkedHashSet<>();

    public ConsistencyValidationStrategy(Selects selects, Roles availableRoles, boolean validateRoles) {
        this.knownSelectKeys = selects != null && selects.configs() != null
                ? selects.configs().keySet()
                : Set.of();
        this.validateRoles = validateRoles;
        this.declaredRoles = availableRoles != null && availableRoles.roles() != null
                ? Set.copyOf(availableRoles.roles()) : Set.of();
        this.contextualRoles = availableRoles != null && availableRoles.contextualRoles() != null
                ? Set.copyOf(availableRoles.contextualRoles()) : Set.of();
    }

    @Override
    public void validate(Object value, String fieldName, String context) {
        if (value instanceof SelectField<?, ?, ?> selectField) {
            validateSelectKey(selectField.values(), fieldName, context);
        } else if (value instanceof MultiSelectValueField<?, ?, ?> multiSelectField) {
            validateSelectKey(multiSelectField.values(), fieldName, context);
        } else if ("fields".equals(fieldName) && value instanceof Map<?, ?> fields) {
            fields.forEach((key, field) -> validate(field, String.valueOf(key), context));
        } else if (validateRoles && ROLE_FIELD_NAMES.contains(fieldName) && value instanceof Collection<?> roles) {
            for (Object role : roles) {
                if (role instanceof String name) {
                    validateRole(name, context + "." + fieldName, !"readOnlyForRoles".equals(fieldName));
                }
            }
        }
    }

    void validateRole(String role, String location, boolean allowContextual) {
        if (role != null && !declaredRoles.contains(role) && !(allowContextual && contextualRoles.contains(role))) {
            errors.add(location + " '" + role + "' is not declared in availableRoles " + declaredRoles
                    + (allowContextual ? " or contextualRoles " + contextualRoles : ""));
        }
    }

    private void validateSelectKey(String selectKey, String fieldName, String context) {
        if (selectKey == null) {
            errors.add("The select field '" + fieldName + "' in " + context
                    + " has no select key configured — set .values(\"<key>\") to the key of a select config"
                    + " registered via Application.selects()");
        } else if (!knownSelectKeys.contains(selectKey)) {
            errors.add("The select field '" + fieldName + "' in " + context + " references select config '"
                    + selectKey + "', but no select with that key is registered. Known keys: " + knownSelectKeys
                    + ". Register it via Application.selects(Selects.builder().configs(Map.of(\"" + selectKey + "\", ...)))");
        }
    }

    public List<String> errors() {
        return List.copyOf(errors);
    }
}
