package com.github.appreciated.vortex_forge.test.jpa.ui.i18n;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractI18nSmokeTest;
import org.springframework.test.context.jdbc.Sql;

@Sql( "i18n_test.sql")
public class JpaI18nTest extends AbstractI18nSmokeTest {
}
