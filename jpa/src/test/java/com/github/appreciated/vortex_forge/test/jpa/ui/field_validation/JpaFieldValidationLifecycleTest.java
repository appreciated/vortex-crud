package com.github.appreciated.vortex_forge.test.jpa.ui.field_validation;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractFieldValidationLifecycleTest;
import org.springframework.test.context.jdbc.Sql;

@Sql( "lifecycle_validation_test.sql")
public class JpaFieldValidationLifecycleTest extends AbstractFieldValidationLifecycleTest {
}
