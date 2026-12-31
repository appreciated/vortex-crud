package com.github.appreciated.vortex_forge.test.jooq.ui.search_route;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractSearchRouteTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

@Sql("search_route_test.sql")
public class JooqSearchRouteTest extends AbstractSearchRouteTest {
}
