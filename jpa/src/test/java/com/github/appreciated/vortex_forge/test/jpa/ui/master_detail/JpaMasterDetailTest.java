package com.github.appreciated.vortex_forge.test.jpa.ui.master_detail;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractMasterDetailTest;
import org.springframework.test.context.jdbc.Sql;

@Sql( "master_detail_test.sql")
public class JpaMasterDetailTest extends AbstractMasterDetailTest {
}
