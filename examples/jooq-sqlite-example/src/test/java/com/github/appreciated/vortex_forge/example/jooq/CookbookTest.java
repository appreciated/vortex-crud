package com.github.appreciated.vortex_forge.example.jooq;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every recipe of the cookbook is compiled code of {@link CookbookRecipes}. */
class CookbookTest {

    @Test
    void recipesAreCompiled() throws IOException {
        String compiled = withoutSpaces(Files.readString(Path.of("src/test/java/com/github/appreciated/vortex_forge/example/jooq/CookbookRecipes.java")));
        var recipes = Pattern.compile("```java\\R(.*?)```", Pattern.DOTALL).matcher(Files.readString(Path.of("../../docs/COOKBOOK.md"))).results()
                .map(recipe -> recipe.group(1)).toList();

        assertTrue(recipes.size() > 10, "No recipes found");
        for (String recipe : recipes) {
            assertTrue(compiled.contains(withoutSpaces(recipe)), "Update CookbookRecipes for this recipe:\n" + recipe);
        }
    }

    private static String withoutSpaces(String code) {
        return code.replaceAll("\\s", "");
    }
}
