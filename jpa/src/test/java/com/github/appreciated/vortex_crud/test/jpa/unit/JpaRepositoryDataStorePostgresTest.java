package com.github.appreciated.vortex_crud.test.jpa.unit;

import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;

@ContextConfiguration(initializers = OwnDatabase.class)
@EnabledIfEnvironmentVariable(named = "POSTGRES_TEST_URL", matches = ".+")
@TestPropertySource(properties = {"spring.datasource.url=${POSTGRES_TEST_URL}", "spring.datasource.driver-class-name=org.postgresql.Driver",
        "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect"})
class JpaRepositoryDataStorePostgresTest extends JpaRepositoryDataStoreTest {

    @Override
    String generatedId() {
        return "SERIAL PRIMARY KEY";
    }
}
