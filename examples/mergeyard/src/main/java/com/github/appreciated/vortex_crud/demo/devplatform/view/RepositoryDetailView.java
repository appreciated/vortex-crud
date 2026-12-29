package com.github.appreciated.vortex_crud.demo.devplatform.view;

import java.util.Locale;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.RepositoryRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.RepositoryStarRecord;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.IssueRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PullRequestRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.*;
import io.github.dr0idbot.vlucide.LucideIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import org.jooq.DSLContext;
import org.jooq.TableRecord;

import java.io.File;
import java.util.List;
import java.util.Objects;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;

public class RepositoryDetailView extends VerticalLayout {
    /** The complete lists are in the routes of the repository. */
    private static final int RECENT = 50;


    private final RepositoryRecord repository;
    private final DSLContext dsl;
    private final GitService gitService;
    private final Integer userId;
    private final JooqDataStore<RepositoryRecord> repositories;
    private final JooqDataStore<RepositoryStarRecord> stars;
    /** Null while the SSH server is turned off. */
    private final String cloneAddress;
    private Span starCount;
    private Button starButton;

    public RepositoryDetailView(RepositoryRecord repository, DSLContext dsl, GitService gitService, Integer userId,
                                JooqDataStore<RepositoryRecord> repositories, JooqDataStore<RepositoryStarRecord> stars, String cloneAddress) {
        this.repositories = repositories;
        this.stars = stars;
        this.cloneAddress = cloneAddress;
        this.userId = userId;
        this.repository = repository;
        this.dsl = dsl;
        this.gitService = gitService;

        setSizeFull();
        setPadding(false);
        setSpacing(false);
        getStyle()
                .set("background-color", "var(--lumo-contrast-5pct)");

        buildView();
    }

    private void buildView() {
        // Header section
        VerticalLayout header = createHeader();
        add(header);

        // Main content area with sidebar
        HorizontalLayout mainContent = new HorizontalLayout();
        mainContent.setSizeFull();
        mainContent.setPadding(true);
        mainContent.setSpacing(true);
        mainContent.getStyle().set("gap", "var(--lumo-space-l)");

        // Main content (left side)
        VerticalLayout contentArea = createContentArea();
        contentArea.setWidth("70%");

        // Sidebar (right side)
        VerticalLayout sidebar = createSidebar();
        sidebar.setWidth("30%");

        mainContent.add(contentArea, sidebar);
        add(mainContent);
    }

    private VerticalLayout createHeader() {
        VerticalLayout header = new VerticalLayout();
        header.setPadding(true);
        header.setSpacing(true);
        header.setWidthFull();
        header.getStyle()
                .set("background-color", "var(--lumo-base-color)")
                .set("border-bottom", "1px solid var(--lumo-contrast-10pct)");

        // Repository name and description
        H1 repoName = new H1(repository.getName());
        repoName.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-xxl, 1.8rem)")
                .set("font-weight", "600");

        if (repository.getDescription() != null && !repository.getDescription().isEmpty()) {
            Paragraph description = new Paragraph(repository.getDescription());
            description.getStyle()
                    .set("margin-top", "var(--lumo-space-xs)")
                    .set("color", "var(--lumo-secondary-text-color)");
            header.add(repoName, description);
        } else {
            header.add(repoName);
        }

        // Stats and action buttons
        HorizontalLayout statsAndActions = new HorizontalLayout();
        statsAndActions.setWidthFull();
        statsAndActions.setJustifyContentMode(FlexComponent.JustifyContentMode.BETWEEN);
        statsAndActions.setAlignItems(FlexComponent.Alignment.CENTER);
        statsAndActions.getStyle().set("margin-top", "var(--lumo-space-m)");

        // Stats
        HorizontalLayout stats = createStatsLayout();

        // Action buttons
        HorizontalLayout actions = new HorizontalLayout();
        actions.setSpacing(true);

        starButton = new Button(getTranslation("repository.star"), LucideIcon.STAR.create());
        starButton.addThemeVariants(ButtonVariant.LUMO_SMALL);
        updateStarButtonState();
        starButton.addClickListener(e -> toggleStar());

        Button editButton = new Button(getTranslation("button.edit"), LucideIcon.PENCIL.create());
        editButton.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);
        editButton.addClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/edit"));

        actions.add(starButton, editButton);
        statsAndActions.add(stats, actions);
        header.add(statsAndActions);

        return header;
    }

    private void updateStarButtonState() {
        if (userId != null) {
            var existingStar = dsl.selectFrom(REPOSITORY_STAR)
                    .where(REPOSITORY_STAR.USER_ID.eq(userId))
                    .and(REPOSITORY_STAR.REPOSITORY_ID.eq(repository.getId()))
                    .fetchOne();

            if (existingStar != null) {
                starButton.setText(getTranslation("repository.unstar"));
                starButton.setIcon(LucideIcon.STAR.create());
                starButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            } else {
                starButton.setText(getTranslation("repository.star"));
                starButton.setIcon(LucideIcon.STAR.create());
                starButton.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
            }
        }
    }

    private void toggleStar() {
        if (userId == null) return;
        var existingStar = dsl.selectFrom(REPOSITORY_STAR)
                .where(REPOSITORY_STAR.USER_ID.eq(userId))
                .and(REPOSITORY_STAR.REPOSITORY_ID.eq(repository.getId()))
                .fetchOne();
        if (existingStar != null) {
            stars.deleteRecord(existingStar);
        } else {
            var star = stars.newInstance();
            star.setUserId(userId);
            star.setRepositoryId(repository.getId());
            stars.insertRecord(star);
        }
        var stored = repositories.getRecordById(repository.getId());
        int count = Objects.requireNonNullElse(stored.getStarCount(), 0) + (existingStar != null ? -1 : 1);
        stored.setStarCount(Math.max(0, count));
        repositories.updateRecordById(stored);
        starCount.setText(String.valueOf(stored.getStarCount()));
        updateStarButtonState();
    }

    private HorizontalLayout createStatsLayout() {
        HorizontalLayout stats = new HorizontalLayout();
        stats.setSpacing(true);
        stats.setAlignItems(FlexComponent.Alignment.CENTER);

        // Stars
        Span starIcon = new Span(LucideIcon.STAR.create());
        starIcon.getStyle().set("color", "var(--lumo-secondary-text-color)");
        starCount = new Span(String.valueOf(repository.getStarCount() != null ? repository.getStarCount() : 0));
        starCount.getStyle().set("font-weight", "600");
        Span starLabel = new Span(getTranslation("repository.stars"));
        starLabel.getStyle().set("color", "var(--lumo-secondary-text-color)");

        HorizontalLayout starStat = new HorizontalLayout(starIcon, starCount, starLabel);
        starStat.setSpacing(true);
        starStat.setAlignItems(FlexComponent.Alignment.CENTER);
        starStat.getStyle().set("gap", "var(--lumo-space-xs, 6px)");

        // Forks
        Span forkIcon = new Span(LucideIcon.GIT_FORK.create());
        forkIcon.getStyle().set("color", "var(--lumo-secondary-text-color)");
        Span forkCount = new Span(String.valueOf(repository.getForkCount() != null ? repository.getForkCount() : 0));
        forkCount.getStyle().set("font-weight", "600");
        Span forkLabel = new Span(getTranslation("repository.forks"));
        forkLabel.getStyle().set("color", "var(--lumo-secondary-text-color)");

        HorizontalLayout forkStat = new HorizontalLayout(forkIcon, forkCount, forkLabel);
        forkStat.setSpacing(true);
        forkStat.setAlignItems(FlexComponent.Alignment.CENTER);
        forkStat.getStyle().set("gap", "var(--lumo-space-xs, 6px)");

        stats.add(starStat, forkStat);
        return stats;
    }

    private VerticalLayout createContentArea() {
        VerticalLayout content = new VerticalLayout();
        content.setPadding(true);
        content.setSpacing(true);
        content.getStyle()
                .set("background-color", "var(--lumo-base-color)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("border", "1px solid var(--lumo-contrast-10pct)");

        Tab overviewTab = new Tab(getTranslation("repository.overview"));
        Tab codeTab = new Tab(getTranslation("repository.code"));
        Tab issuesTab = new Tab(getTranslation("route.issues.title"));
        Tab prsTab = new Tab(getTranslation("route.pull-requests.title"));
        Tab wikiTab = new Tab(getTranslation("route.wiki.title"));

        Tabs tabs = new Tabs(overviewTab, codeTab, issuesTab, prsTab, wikiTab);

        VerticalLayout tabContent = new VerticalLayout();
        tabContent.setPadding(false);
        tabContent.setSpacing(true);

        // Initial content
        showOverview(tabContent);

        tabs.addSelectedChangeListener(event -> {
            tabContent.removeAll();
            Tab selectedTab = event.getSelectedTab();
            if (selectedTab.equals(overviewTab)) {
                showOverview(tabContent);
            } else if (selectedTab.equals(codeTab)) {
                showCode(tabContent, "");
            } else if (selectedTab.equals(issuesTab)) {
                showIssues(tabContent);
            } else if (selectedTab.equals(prsTab)) {
                showPullRequests(tabContent);
            } else if (selectedTab.equals(wikiTab)) {
                showWiki(tabContent);
            }
        });

        content.add(tabs, tabContent);
        return content;
    }

    private void showCode(VerticalLayout container, String path) {
        if (path != null && !path.isEmpty()) {
            Button backButton = new Button("..", e -> {
                String parentPath = new File(path).getParent();
                container.removeAll();
                showCode(container, parentPath == null ? "" : parentPath);
            });
            backButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
            container.add(backButton);
        }

        if (cloneAddress != null) {
            container.add(new Pre("git clone " + cloneAddress + repository.getSlug()));
        }
        List<GitService.FileEntry> files = gitService.listFiles(repository.getId(), path);
        if (files.isEmpty()) {
            container.add(new Paragraph(getTranslation("repository.no-files")));
            return;
        }

        Grid<GitService.FileEntry> grid = new Grid<>();
        grid.addComponentColumn(entry -> {
            var icon = (entry.isDirectory() ? LucideIcon.FOLDER : LucideIcon.FILE_CODE).create();
            icon.setSize("16px");
            icon.getStyle().set("color", entry.isDirectory() ? "var(--lumo-primary-text-color)" : "var(--lumo-secondary-text-color)");
            Span name = new Span(entry.name());
            HorizontalLayout row = new HorizontalLayout(icon, name);
            row.setAlignItems(FlexComponent.Alignment.CENTER);
            row.setSpacing(true);
            return row;
        }).setHeader(getTranslation("route.repositories.labels.name"));

        grid.addItemClickListener(e -> {
            GitService.FileEntry entry = e.getItem();
            if (entry.isDirectory()) {
                container.removeAll();
                showCode(container, entry.path());
            } else {
                showFileContent(container, entry.path());
            }
        });

        grid.setItems(files);
        container.add(grid);
    }

    private void showFileContent(VerticalLayout container, String path) {
        container.removeAll();
        Button backButton = new Button(getTranslation("repository.back-to-files"), e -> {
            container.removeAll();
            String parentPath = new File(path).getParent();
            showCode(container, parentPath == null ? "" : parentPath);
        });
        backButton.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        container.add(backButton);

        String content = gitService.getFileContent(repository.getId(), path);

        Pre codeBlock = new Pre();
        codeBlock.setText(content);
        codeBlock.getStyle().set("background-color", "var(--lumo-contrast-5pct)");
        codeBlock.getStyle().set("padding", "var(--lumo-space-m)");
        codeBlock.getStyle().set("border-radius", "var(--lumo-border-radius-m)");
        codeBlock.getStyle().set("overflow", "auto");
        codeBlock.setWidthFull();

        container.add(codeBlock);
    }

    private void showOverview(VerticalLayout container) {
        // README section
        if (repository.getReadmeContent() != null && !repository.getReadmeContent().isEmpty()) {
            H2 readmeHeader = new H2("README.md");
            readmeHeader.getStyle()
                    .set("margin-top", "var(--lumo-space-m)")
                    .set("padding-bottom", "var(--lumo-space-m)")
                    .set("border-bottom", "1px solid var(--lumo-contrast-10pct)");

            Div readmeContent = new Div();
            readmeContent.getStyle()
                    .set("padding", "var(--lumo-space-m)")
                    .set("white-space", "pre-wrap")
                    .set("font-family", "var(--lumo-font-family)")
                    .set("line-height", "1.6");
            readmeContent.setText(repository.getReadmeContent().replace("\\n", "\n"));

            container.add(readmeHeader, readmeContent);
        } else {
            Paragraph noReadme = new Paragraph(getTranslation("repository.no-readme"));
            noReadme.getStyle().set("color", "var(--lumo-secondary-text-color)");
            noReadme.getStyle().set("padding", "var(--lumo-space-m)");
            container.add(noReadme);
        }
    }

    private void showIssues(VerticalLayout container) {
        List<IssueRecord> issues = dsl.selectFrom(ISSUE)
                .where(ISSUE.REPOSITORY_ID.eq(repository.getId()))
                .orderBy(ISSUE.ID.desc()).limit(RECENT)
                .fetch();

        if (issues.isEmpty()) {
             container.add(new Paragraph(getTranslation("repository.no-issues")));
             return;
        }

        Grid<IssueRecord> grid = new Grid<>();
        grid.addColumn(IssueRecord::getTitle).setHeader(getTranslation("route.issues.labels.title"));
        grid.addColumn(issue -> option("issue-state", issue.getState())).setHeader(getTranslation("route.issues.labels.state"));
        grid.addColumn(issue -> option("priority", issue.getPriority())).setHeader(getTranslation("route.issues.labels.priority"));
        grid.setItems(issues);
        grid.addItemClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/issues/" + e.getItem().getId()));

        // Add link to full issues view
        Button viewAllIssues = new Button(getTranslation("repository.all-issues"), LucideIcon.ARROW_RIGHT.create());
        viewAllIssues.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        viewAllIssues.addClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/issues"));

        container.add(grid, viewAllIssues);
    }

    private void showPullRequests(VerticalLayout container) {
        List<PullRequestRecord> prs = dsl.selectFrom(PULL_REQUEST)
                .where(PULL_REQUEST.REPOSITORY_ID.eq(repository.getId()))
                .orderBy(PULL_REQUEST.ID.desc()).limit(RECENT)
                .fetch();

        if (prs.isEmpty()) {
             container.add(new Paragraph(getTranslation("repository.no-pull-requests")));
             return;
        }

        Grid<PullRequestRecord> grid = new Grid<>();
        grid.addColumn(PullRequestRecord::getTitle).setHeader(getTranslation("route.issues.labels.title"));
        grid.addColumn(request -> option("pull-request-state", request.getState())).setHeader(getTranslation("route.issues.labels.state"));
        grid.addColumn(PullRequestRecord::getSourceBranch).setHeader(getTranslation("route.pull-requests.labels.source_branch"));
        grid.addColumn(PullRequestRecord::getTargetBranch).setHeader(getTranslation("route.pull-requests.labels.target_branch"));
        grid.setItems(prs);
        grid.addItemClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/pull-requests/" + e.getItem().getId()));

        // Add link to full pull requests view
        Button viewAllPRs = new Button(getTranslation("repository.all-pull-requests"), LucideIcon.ARROW_RIGHT.create());
        viewAllPRs.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        viewAllPRs.addClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/pull-requests"));

        container.add(grid, viewAllPRs);
    }

    private void showWiki(VerticalLayout container) {
         var wikiPages = dsl.selectFrom(WIKI_PAGE)
                .where(WIKI_PAGE.REPOSITORY_ID.eq(repository.getId()))
                .orderBy(WIKI_PAGE.ID).limit(RECENT)
                .fetch();

        if (wikiPages.isEmpty()) {
             container.add(new Paragraph(getTranslation("repository.no-wiki-pages")));
             return;
        }

        // Simple list for now
        wikiPages.forEach(page -> {
            VerticalLayout pageLayout = new VerticalLayout();
            pageLayout.add(new H2(page.getTitle()));
            Div content = new Div();
            content.setText(Objects.requireNonNullElse(page.getContent(), "").replace("\\n", "\n"));
            content.getStyle().set("white-space", "pre-wrap");
            pageLayout.add(content);
            container.add(pageLayout);
        });
    }

    private VerticalLayout createSidebar() {
        VerticalLayout sidebar = new VerticalLayout();
        sidebar.setPadding(false);
        sidebar.setSpacing(true);

        // About section
        VerticalLayout aboutSection = new VerticalLayout();
        aboutSection.setPadding(true);
        aboutSection.setSpacing(true);
        aboutSection.getStyle()
                .set("background-color", "var(--lumo-base-color)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("border", "1px solid var(--lumo-contrast-10pct)");

        H2 aboutHeader = new H2(getTranslation("repository.about"));
        aboutHeader.getStyle().set("margin-top", "0").set("font-size", "var(--lumo-font-size-m)");
        aboutSection.add(aboutHeader);

        // Visibility
        if (repository.getVisibility() != null) {
            HorizontalLayout visibilityRow = createInfoRow(LucideIcon.EYE,
                getTranslation("route.repositories.labels.visibility"),
                option("repository-visibility", repository.getVisibility()));
            aboutSection.add(visibilityRow);
        }

        // Default branch
        if (repository.getDefaultBranch() != null && !repository.getDefaultBranch().isEmpty()) {
            HorizontalLayout branchRow = createInfoRow(LucideIcon.GIT_BRANCH,
                getTranslation("route.repositories.labels.default_branch"),
                repository.getDefaultBranch());
            aboutSection.add(branchRow);
        }

        // Language
        if (repository.getLanguage() != null && !repository.getLanguage().isEmpty()) {
            HorizontalLayout languageRow = createInfoRow(LucideIcon.CODE,
                getTranslation("route.repositories.labels.language"),
                repository.getLanguage());
            aboutSection.add(languageRow);
        }

        String base = "repositories/" + repository.getId() + "/";
        sidebar.add(new H3(getTranslation("route.settings.repository")),
                new Anchor(base + "milestones", getTranslation("route.milestones.title")),
                new Anchor(base + "releases", getTranslation("route.releases.title")),
                new Anchor(base + "pipelines", getTranslation("route.pipelines.title")),
                new Anchor(base + "secrets", getTranslation("route.pipeline-secrets.title")),
                aboutSection);

        // Topics section
        if (repository.getTopics() != null && !repository.getTopics().isEmpty()) {
            VerticalLayout topicsSection = new VerticalLayout();
            topicsSection.setPadding(true);
            topicsSection.setSpacing(true);
            topicsSection.getStyle()
                    .set("background-color", "var(--lumo-base-color)")
                    .set("border-radius", "var(--lumo-border-radius-m)")
                    .set("border", "1px solid var(--lumo-contrast-10pct)");

            H2 topicsHeader = new H2(getTranslation("route.repositories.labels.topics"));
            topicsHeader.getStyle().set("margin-top", "0").set("font-size", "var(--lumo-font-size-m)");

            HorizontalLayout topicTags = new HorizontalLayout();
            topicTags.setSpacing(true);
            topicTags.getStyle().set("flex-wrap", "wrap");

            String[] topics = repository.getTopics().split(",");
            for (String topic : topics) {
                Span topicTag = new Span(topic.trim());
                topicTag.getStyle()
                        .set("background-color", "var(--lumo-primary-color-10pct)")
                        .set("color", "var(--lumo-primary-text-color)")
                        .set("padding", "var(--lumo-space-xs) var(--lumo-space-s)")
                        .set("border-radius", "var(--lumo-border-radius-m)")
                        .set("font-size", "var(--lumo-font-size-s)");
                topicTags.add(topicTag);
            }

            topicsSection.add(topicsHeader, topicTags);
            sidebar.add(topicsSection);
        }

        return sidebar;
    }

    private String option(String select, Enum<?> value) {
        return value == null ? "" : getTranslation("selects." + select + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private HorizontalLayout createInfoRow(LucideIcon icon, String label, String value) {
        HorizontalLayout row = new HorizontalLayout();
        row.setSpacing(true);
        row.setAlignItems(FlexComponent.Alignment.CENTER);
        row.setWidthFull();

        var iconComponent = icon.create();
        iconComponent.setSize("16px");
        iconComponent.getStyle().set("color", "var(--lumo-secondary-text-color)");

        Span labelSpan = new Span(label + ":");
        labelSpan.getStyle()
                .set("color", "var(--lumo-secondary-text-color)")
                .set("font-size", "var(--lumo-font-size-s)");

        Span valueSpan = new Span(value);
        valueSpan.getStyle()
                .set("font-weight", "500")
                .set("font-size", "var(--lumo-font-size-s)");

        row.add(iconComponent, labelSpan, valueSpan);
        return row;
    }
}
