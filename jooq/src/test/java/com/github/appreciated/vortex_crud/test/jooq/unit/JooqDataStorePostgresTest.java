package com.github.appreciated.vortex_crud.test.jooq.unit;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.TestPropertySource;

@EnabledIfEnvironmentVariable(named = "POSTGRES_TEST_URL", matches = ".+")
@TestPropertySource(properties = {"spring.datasource.url=${POSTGRES_TEST_URL}", "spring.datasource.driver-class-name=org.postgresql.Driver"})
class JooqDataStorePostgresTest extends JooqDataStoreTest {

    @Override
    String generatedId() {
        return "SERIAL PRIMARY KEY";
    }
}
