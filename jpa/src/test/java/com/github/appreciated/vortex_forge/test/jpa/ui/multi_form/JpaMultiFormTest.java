package com.github.appreciated.vortex_forge.test.jpa.ui.multi_form;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractMultiFormRouteTest;
import org.springframework.test.context.jdbc.Sql;

@Sql( "multi_form_test.sql")
public class JpaMultiFormTest extends AbstractMultiFormRouteTest {
}
