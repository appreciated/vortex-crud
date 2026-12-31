package com.github.appreciated.vortex_forge.test.jpa.ui.missing_features;

import com.github.appreciated.vortex_forge.ui_test_base.tests.AbstractMissingFeaturesFieldsTest;
import org.springframework.test.context.jdbc.Sql;

@Sql( "missing_features_test.sql")
public class JpaMissingFeaturesFieldsTest extends AbstractMissingFeaturesFieldsTest {

    @Override
    protected String getPath() {
        return "missing-features-test-new";
    }
}
