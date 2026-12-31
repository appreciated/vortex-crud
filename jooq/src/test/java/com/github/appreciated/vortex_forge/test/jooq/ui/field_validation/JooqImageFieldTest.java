package com.github.appreciated.vortex_forge.test.jooq.ui.field_validation;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractImageFieldTest;
import org.springframework.test.context.jdbc.Sql;

@Sql("image_field_validation_test.sql")
public class JooqImageFieldTest extends AbstractImageFieldTest {
}
