package com.github.appreciated.vortex_forge.test.jooq.ui.one_to_many;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractOneToManyFieldTest;
import org.springframework.test.context.jdbc.Sql;

@Sql("one_to_many_test.sql")
public class JooqOneToManyFieldTest extends AbstractOneToManyFieldTest {
}
