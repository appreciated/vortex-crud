package com.github.appreciated.vortex_forge.test.jpa.ui.additional_fields.lifecycle;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractLifecycleTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

@Sql( "lifecycle_test.sql")
public class JpaLifecycleTest extends AbstractLifecycleTest {
}
