package com.github.appreciated.vortex_forge.demo.devplatform.view;

import com.github.appreciated.vortex_forge.core.security.CurrentUser;
import com.github.appreciated.vortex_forge.core.ui.factories.route.view.CustomViewFactory;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.RepositoryRecord;
import com.github.appreciated.vortex_forge.demo.devplatform.jooq.tables.records.RepositoryStarRecord;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.demo.devplatform.service.GitService;
import com.vaadin.flow.component.Component;
import org.jooq.DSLContext;
import org.jooq.TableRecord;

public class RepositoryDetailViewFactory implements CustomViewFactory<TableRecord<?>> {

    private final DSLContext dsl;
    private final GitService gitService;
    private final CurrentUser currentUser;
    private final JooqDataStore<RepositoryRecord> repositories;
    private final JooqDataStore<RepositoryStarRecord> stars;
    private final String cloneAddress;

    public RepositoryDetailViewFactory(DSLContext dsl, GitService gitService, CurrentUser currentUser,
                                       JooqDataStore<RepositoryRecord> repositories, JooqDataStore<RepositoryStarRecord> stars, String cloneAddress) {
        this.repositories = repositories;
        this.stars = stars;
        this.cloneAddress = cloneAddress;
        this.currentUser = currentUser;
        this.dsl = dsl;
        this.gitService = gitService;
    }

    @Override
    public Component create(TableRecord<?> record) {
        return new RepositoryDetailView((RepositoryRecord) record, dsl, gitService, currentUser.id(), repositories, stars, cloneAddress);
    }
}
