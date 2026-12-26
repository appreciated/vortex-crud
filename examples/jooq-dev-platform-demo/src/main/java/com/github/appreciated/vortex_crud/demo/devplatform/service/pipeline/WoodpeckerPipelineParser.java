package com.github.appreciated.vortex_crud.demo.devplatform.service.pipeline;

import com.github.appreciated.vortex_crud.core.entity.data_store.HookValidationException;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.YAMLException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.PIPELINE;

/**
 * Parser for <a href="https://woodpecker-ci.org/docs/usage/workflow-syntax">Woodpecker CI</a>
 * workflow YAML ({@code .woodpecker.yml}).
 * <p>
 * Supports both Woodpecker v2/v3 list-style {@code steps:} and v1 map-style {@code steps:},
 * extracting each step's {@code name}, OCI {@code image}, optional {@code group}/{@code stage},
 * and {@code commands}.
 */
public final class WoodpeckerPipelineParser {

    public record ParsedStep(int stepOrder, String stage, String name, String containerImage, String command) {
    }

    private WoodpeckerPipelineParser() {
    }

    @SuppressWarnings("unchecked")
    public static List<ParsedStep> parse(String yamlContent) {
        if (yamlContent == null || yamlContent.isBlank()) {
            return List.of();
        }

        Object loaded;
        try {
            loaded = new Yaml().load(yamlContent);
        } catch (YAMLException e) {
            throw HookValidationException.builder()
                    .fieldError(PIPELINE.DEFINITION_YAML, "Invalid Woodpecker YAML: " + e.getMessage())
                    .build();
        }

        if (!(loaded instanceof Map<?, ?> root)) {
            throw HookValidationException.builder()
                    .fieldError(PIPELINE.DEFINITION_YAML, "Woodpecker YAML root must be a mapping containing 'steps'")
                    .build();
        }

        Object stepsObj = root.get("steps");
        if (stepsObj == null) {
            throw HookValidationException.builder()
                    .fieldError(PIPELINE.DEFINITION_YAML, "Woodpecker YAML must define a 'steps' section")
                    .build();
        }

        List<ParsedStep> result = new ArrayList<>();
        int order = 1;

        if (stepsObj instanceof List<?> stepList) {
            for (Object entry : stepList) {
                if (!(entry instanceof Map<?, ?> stepMap)) {
                    throw HookValidationException.builder()
                            .fieldError(PIPELINE.DEFINITION_YAML, "Each entry in 'steps' must be a mapping")
                            .build();
                }
                String name = stringOrDefault(stepMap.get("name"), "step-" + order);
                result.add(parseStepMap(order++, name, (Map<String, Object>) stepMap));
            }
        } else if (stepsObj instanceof Map<?, ?> stepMapByName) {
            for (Map.Entry<?, ?> entry : stepMapByName.entrySet()) {
                String name = String.valueOf(entry.getKey());
                if (!(entry.getValue() instanceof Map<?, ?> stepMap)) {
                    throw HookValidationException.builder()
                            .fieldError(PIPELINE.DEFINITION_YAML, "Step '" + name + "' must be a mapping")
                            .build();
                }
                result.add(parseStepMap(order++, name, (Map<String, Object>) stepMap));
            }
        } else {
            throw HookValidationException.builder()
                    .fieldError(PIPELINE.DEFINITION_YAML, "'steps' must be a list or mapping of step definitions")
                    .build();
        }

        if (result.isEmpty()) {
            throw HookValidationException.builder()
                    .fieldError(PIPELINE.DEFINITION_YAML, "'steps' must contain at least one step")
                    .build();
        }

        return result;
    }

    private static ParsedStep parseStepMap(int order, String name, Map<String, Object> stepMap) {
        String image = stringOrDefault(stepMap.get("image"), null);
        String stage = stringOrDefault(stepMap.get("group"),
                stringOrDefault(stepMap.get("stage"), name));

        Object commandsObj = stepMap.get("commands");
        String command;
        if (commandsObj instanceof List<?> cmdList) {
            List<String> lines = cmdList.stream()
                    .filter(c -> c != null && !c.toString().isBlank())
                    .map(Object::toString)
                    .toList();
            command = String.join(" && ", lines);
        } else if (commandsObj instanceof String s) {
            command = s.trim();
        } else {
            command = "";
        }

        if (command.isBlank()) {
            throw HookValidationException.builder()
                    .fieldError(PIPELINE.DEFINITION_YAML, "Step '" + name + "' must define at least one command")
                    .build();
        }

        return new ParsedStep(order, stage, name, image, command);
    }

    private static String stringOrDefault(Object value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String s = value.toString().trim();
        return s.isEmpty() ? fallback : s;
    }
}
