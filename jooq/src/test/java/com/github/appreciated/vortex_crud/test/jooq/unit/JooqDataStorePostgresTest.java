package com.github.appreciated.vortex_crud.test.jooq.unit;

import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

@ContextConfiguration(initializers = OwnDatabase.class)
@EnabledIfEnvironmentVariable(named = "POSTGRES_TEST_URL", matches = ".+")
@TestPropertySource(properties = {"spring.datasource.url=${POSTGRES_TEST_URL}", "spring.datasource.driver-class-name=org.postgresql.Driver"})
class JooqDataStorePostgresTest extends JooqDataStoreTest {

    @Override
    String generatedId() {
        return "SERIAL PRIMARY KEY";
    }
}
