package com.github.appreciated.vortex_forge.test.jooq.ui.field_validation;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractSelectFieldTest;
import org.springframework.test.context.jdbc.Sql;

@Sql("select_field_validation_test.sql")
public class JooqSelectFieldValidationTest extends AbstractSelectFieldTest {
}
