package com.github.appreciated.vortex_crud.demo.devplatform.view;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import com.github.appreciated.vortex_crud.core.ui.components.AccessibleClick;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.IssueRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.PullRequestRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.RepositoryRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.jooq.tables.records.RepositoryStarRecord;
import com.github.appreciated.vortex_crud.demo.devplatform.service.GitService;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.DSLContext;

import static com.github.appreciated.vortex_crud.demo.devplatform.jooq.Tables.*;

@CssImport("./vortex-route-header.css")
@CssImport("./mergeyard-repo.css")
public class RepositoryDetailView extends Div {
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
    private Tabs tabs;
    private Tab codeTab;
    private Div tabContent;

    public RepositoryDetailView(RepositoryRecord repository, DSLContext dsl, GitService gitService, Integer userId,
                                JooqDataStore<RepositoryRecord> repositories, JooqDataStore<RepositoryStarRecord> stars, String cloneAddress) {
        this.repositories = repositories;
        this.stars = stars;
        this.cloneAddress = cloneAddress;
        this.userId = userId;
        this.repository = repository;
        this.dsl = dsl;
        this.gitService = gitService;

        addClassName("repo-detail");
        buildView();
    }

    private void buildView() {
        add(createHeader());

        Tab overviewTab = new Tab(getTranslation("repository.overview"));
        codeTab = new Tab(getTranslation("repository.code"));
        Tab issuesTab = new Tab(getTranslation("route.issues.title"));
        Tab prsTab = new Tab(getTranslation("route.pull-requests.title"));
        Tab wikiTab = new Tab(getTranslation("route.wiki.title"));

        tabs = new Tabs(overviewTab, codeTab, issuesTab, prsTab, wikiTab);
        tabs.addClassName("repo-tabs");

        tabContent = new Div();
        tabContent.addClassName("repo-main");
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

        Div layout = new Div(tabContent, createSidebar());
        layout.addClassName("repo-layout");

        add(tabs, layout);
    }

    private Div createHeader() {
        Div header = new Div();
        header.addClassName("repo-header");

        Component repoIcon = LucideIcon.FOLDER_GIT_2.create();
        repoIcon.addClassName("vortex-route-header-icon");
        repoIcon.getElement().setAttribute("aria-hidden", "true");

        H1 repoName = new H1(repository.getName());
        repoName.addClassName("vortex-route-title");

        Div titleGroup = new Div(repoIcon, repoName);
        titleGroup.addClassName("repo-title-group");

        if (repository.getVisibility() != null) {
            Span visibilityBadge = new Span(option("repository-visibility", repository.getVisibility()));
            visibilityBadge.addClassName("repo-visibility-badge");
            titleGroup.add(visibilityBadge);
        }

        Div actions = new Div();
        actions.addClassName("repo-actions");

        starButton = new Button(getTranslation("repository.star"), LucideIcon.STAR.create());
        starButton.addThemeVariants(ButtonVariant.LUMO_SMALL);
        updateStarButtonState();
        starButton.addClickListener(e -> toggleStar());

        Button editButton = new Button(getTranslation("button.edit"), LucideIcon.PENCIL.create());
        editButton.addThemeVariants(ButtonVariant.LUMO_SMALL, ButtonVariant.LUMO_PRIMARY);
        editButton.addClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/settings/general"));

        actions.add(starButton, editButton);
        header.add(titleGroup, actions);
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
        if (starCount != null) {
            starCount.setText(String.valueOf(stored.getStarCount()));
        }
        updateStarButtonState();
    }

    private void showOverview(Div container) {
        List<GitService.FileEntry> rootFiles = gitService.listFiles(repository.getId(), "");
        if (!rootFiles.isEmpty()) {
            container.add(createFilePreviewCard(rootFiles));
        }

        Div readmeCard = new Div();
        readmeCard.addClassNames("repo-card", "repo-readme-card");

        var readmeIcon = LucideIcon.FILE_TEXT.create();
        readmeIcon.setSize("16px");
        readmeIcon.getElement().setAttribute("aria-hidden", "true");
        Div readmeHeader = new Div(readmeIcon, new Span("README.md"));
        readmeHeader.addClassName("repo-card-header");
        readmeCard.add(readmeHeader);

        Div readmeBody = new Div();
        readmeBody.addClassName("repo-readme-body");
        if (repository.getReadmeContent() != null && !repository.getReadmeContent().isBlank()) {
            renderSimpleMarkdown(readmeBody, repository.getReadmeContent().replace("\\n", "\n"));
        } else {
            Paragraph noReadme = new Paragraph(getTranslation("repository.no-readme"));
            noReadme.addClassName("repo-description");
            readmeBody.add(noReadme);
        }
        readmeCard.add(readmeBody);
        container.add(readmeCard);
    }

    private Div createFilePreviewCard(List<GitService.FileEntry> files) {
        Div card = new Div();
        card.addClassName("repo-card");

        var branchIcon = LucideIcon.GIT_BRANCH.create();
        branchIcon.setSize("16px");
        branchIcon.getElement().setAttribute("aria-hidden", "true");
        String branch = repository.getDefaultBranch() != null && !repository.getDefaultBranch().isBlank()
                ? repository.getDefaultBranch()
                : "main";
        Div header = new Div(branchIcon, new Span(branch));
        header.addClassName("repo-card-header");
        card.add(header);

        Div list = new Div();
        list.addClassName("repo-file-list");
        for (GitService.FileEntry entry : files) {
            var icon = (entry.isDirectory() ? LucideIcon.FOLDER : LucideIcon.FILE_CODE).create();
            icon.setSize("16px");
            icon.getElement().setAttribute("aria-hidden", "true");
            icon.getStyle().set("color", entry.isDirectory()
                    ? "var(--aura-accent-text-color, var(--lumo-primary-text-color))"
                    : "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
            Div row = new Div(icon, new Span(entry.name()));
            row.addClassName("repo-file-row");
            AccessibleClick.makeClickable(row, () -> {
                tabs.setSelectedTab(codeTab);
                tabContent.removeAll();
                if (entry.isDirectory()) {
                    showCode(tabContent, entry.path());
                } else {
                    showFileContent(tabContent, entry.path());
                }
            });
            list.add(row);
        }
        card.add(list);
        return card;
    }

    private void renderSimpleMarkdown(Div target, String markdown) {
        UnorderedList currentList = null;
        StringBuilder paragraph = new StringBuilder();
        for (String rawLine : markdown.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                flushParagraph(target, paragraph);
                currentList = null;
                continue;
            }
            if (line.startsWith("### ")) {
                flushParagraph(target, paragraph);
                currentList = null;
                target.add(new H4(line.substring(4).trim()));
            } else if (line.startsWith("## ")) {
                flushParagraph(target, paragraph);
                currentList = null;
                target.add(new H3(line.substring(3).trim()));
            } else if (line.startsWith("# ")) {
                flushParagraph(target, paragraph);
                currentList = null;
                target.add(new H2(line.substring(2).trim()));
            } else if (line.startsWith("- ") || line.startsWith("* ")) {
                flushParagraph(target, paragraph);
                if (currentList == null) {
                    currentList = new UnorderedList();
                    target.add(currentList);
                }
                currentList.add(new ListItem(line.substring(2).trim()));
            } else {
                currentList = null;
                if (!paragraph.isEmpty()) {
                    paragraph.append(' ');
                }
                paragraph.append(line);
            }
        }
        flushParagraph(target, paragraph);
    }

    private void flushParagraph(Div target, StringBuilder paragraph) {
        if (!paragraph.isEmpty()) {
            target.add(new Paragraph(paragraph.toString()));
            paragraph.setLength(0);
        }
    }

    private void showCode(Div container, String path) {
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
            Pre cloneBlock = new Pre("git clone " + cloneAddress + repository.getSlug());
            cloneBlock.addClassName("repo-code-block");
            container.add(cloneBlock);
        }
        List<GitService.FileEntry> files = gitService.listFiles(repository.getId(), path);
        if (files.isEmpty()) {
            Paragraph empty = new Paragraph(getTranslation("repository.no-files"));
            empty.addClassName("repo-description");
            container.add(empty);
            return;
        }

        Grid<GitService.FileEntry> grid = new Grid<>();
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        grid.addComponentColumn(entry -> {
            var icon = (entry.isDirectory() ? LucideIcon.FOLDER : LucideIcon.FILE_CODE).create();
            icon.setSize("16px");
            icon.getStyle().set("color", entry.isDirectory()
                    ? "var(--aura-accent-text-color, var(--lumo-primary-text-color))"
                    : "var(--vaadin-text-color-secondary, var(--lumo-secondary-text-color))");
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
        Div card = new Div(grid);
        card.addClassName("repo-card");
        container.add(card);
    }

    private void showFileContent(Div container, String path) {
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
        codeBlock.addClassName("repo-code-block");
        container.add(codeBlock);
    }

    private void showIssues(Div container) {
        List<IssueRecord> issues = dsl.selectFrom(ISSUE)
                .where(ISSUE.REPOSITORY_ID.eq(repository.getId()))
                .orderBy(ISSUE.ID.desc()).limit(RECENT)
                .fetch();

        if (issues.isEmpty()) {
            Paragraph empty = new Paragraph(getTranslation("repository.no-issues"));
            empty.addClassName("repo-description");
            container.add(empty);
            return;
        }

        Grid<IssueRecord> grid = new Grid<>();
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        grid.addColumn(IssueRecord::getTitle).setHeader(getTranslation("route.issues.labels.title"));
        grid.addColumn(issue -> option("issue-state", issue.getState())).setHeader(getTranslation("route.issues.labels.state"));
        grid.addColumn(issue -> option("priority", issue.getPriority())).setHeader(getTranslation("route.issues.labels.priority"));
        grid.setItems(issues);
        grid.addItemClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/issues/" + e.getItem().getId()));

        Button viewAllIssues = new Button(getTranslation("repository.all-issues"), LucideIcon.ARROW_RIGHT.create());
        viewAllIssues.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        viewAllIssues.addClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/issues"));

        Div card = new Div(grid);
        card.addClassName("repo-card");
        container.add(card, viewAllIssues);
    }

    private void showPullRequests(Div container) {
        List<PullRequestRecord> prs = dsl.selectFrom(PULL_REQUEST)
                .where(PULL_REQUEST.REPOSITORY_ID.eq(repository.getId()))
                .orderBy(PULL_REQUEST.ID.desc()).limit(RECENT)
                .fetch();

        if (prs.isEmpty()) {
            Paragraph empty = new Paragraph(getTranslation("repository.no-pull-requests"));
            empty.addClassName("repo-description");
            container.add(empty);
            return;
        }

        Grid<PullRequestRecord> grid = new Grid<>();
        grid.addThemeVariants(GridVariant.LUMO_NO_BORDER);
        grid.addColumn(PullRequestRecord::getTitle).setHeader(getTranslation("route.issues.labels.title"));
        grid.addColumn(request -> option("pull-request-state", request.getState())).setHeader(getTranslation("route.issues.labels.state"));
        grid.addColumn(PullRequestRecord::getSourceBranch).setHeader(getTranslation("route.pull-requests.labels.source_branch"));
        grid.addColumn(PullRequestRecord::getTargetBranch).setHeader(getTranslation("route.pull-requests.labels.target_branch"));
        grid.setItems(prs);
        grid.addItemClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/pull-requests/" + e.getItem().getId()));

        Button viewAllPRs = new Button(getTranslation("repository.all-pull-requests"), LucideIcon.ARROW_RIGHT.create());
        viewAllPRs.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        viewAllPRs.addClickListener(e -> UI.getCurrent().navigate("repositories/" + repository.getId() + "/pull-requests"));

        Div card = new Div(grid);
        card.addClassName("repo-card");
        container.add(card, viewAllPRs);
    }

    private void showWiki(Div container) {
        var wikiPages = dsl.selectFrom(WIKI_PAGE)
                .where(WIKI_PAGE.REPOSITORY_ID.eq(repository.getId()))
                .orderBy(WIKI_PAGE.ID).limit(RECENT)
                .fetch();

        if (wikiPages.isEmpty()) {
            Paragraph empty = new Paragraph(getTranslation("repository.no-wiki-pages"));
            empty.addClassName("repo-description");
            container.add(empty);
            return;
        }

        wikiPages.forEach(page -> {
            Div card = new Div();
            card.addClassName("repo-card");
            Div header = new Div(new Span(page.getTitle()));
            header.addClassName("repo-card-header");
            Div body = new Div();
            body.addClassName("repo-readme-body");
            renderSimpleMarkdown(body, Objects.requireNonNullElse(page.getContent(), "").replace("\\n", "\n"));
            card.add(header, body);
            container.add(card);
        });
    }

    private Div createSidebar() {
        Div rail = new Div();
        rail.addClassName("repo-rail");

        Div aboutCard = new Div();
        aboutCard.addClassName("repo-card");

        Div aboutHeader = new Div(new Span(getTranslation("repository.about")));
        aboutHeader.addClassName("repo-card-header");
        aboutCard.add(aboutHeader);

        Div aboutBody = new Div();
        aboutBody.addClassName("repo-card-body");

        if (repository.getDescription() != null && !repository.getDescription().isBlank()) {
            Paragraph description = new Paragraph(repository.getDescription());
            description.addClassName("repo-description");
            aboutBody.add(description);
        }

        Div metaList = new Div();
        metaList.addClassName("repo-meta-list");

        if (repository.getVisibility() != null) {
            metaList.add(createInfoRow(LucideIcon.EYE,
                    getTranslation("route.repositories.labels.visibility"),
                    new Span(option("repository-visibility", repository.getVisibility()))));
        }

        if (repository.getDefaultBranch() != null && !repository.getDefaultBranch().isBlank()) {
            Span branchValue = new Span(repository.getDefaultBranch());
            branchValue.addClassName("repo-branch-pill");
            metaList.add(createInfoRow(LucideIcon.GIT_BRANCH,
                    getTranslation("route.repositories.labels.default_branch"),
                    branchValue));
        }

        if (repository.getLanguage() != null && !repository.getLanguage().isBlank()) {
            metaList.add(createInfoRow(LucideIcon.CODE,
                    getTranslation("route.repositories.labels.language"),
                    new Span(repository.getLanguage())));
        }

        starCount = new Span(String.valueOf(Objects.requireNonNullElse(repository.getStarCount(), 0)));
        metaList.add(createInfoRow(LucideIcon.STAR, getTranslation("repository.stars"), starCount));

        Span forkCount = new Span(String.valueOf(Objects.requireNonNullElse(repository.getForkCount(), 0)));
        metaList.add(createInfoRow(LucideIcon.GIT_FORK, getTranslation("repository.forks"), forkCount));

        int issueTotal = dsl.fetchCount(ISSUE, ISSUE.REPOSITORY_ID.eq(repository.getId()));
        metaList.add(createInfoRow(LucideIcon.CIRCLE_DOT, getTranslation("route.issues.title"), new Span(String.valueOf(issueTotal))));

        int prTotal = dsl.fetchCount(PULL_REQUEST, PULL_REQUEST.REPOSITORY_ID.eq(repository.getId()));
        metaList.add(createInfoRow(LucideIcon.GIT_PULL_REQUEST, getTranslation("route.pull-requests.title"), new Span(String.valueOf(prTotal))));

        aboutBody.add(metaList);

        if (repository.getTopics() != null && !repository.getTopics().isBlank()) {
            Div topicTags = new Div();
            topicTags.addClassName("repo-topics");
            for (String topic : repository.getTopics().split(",")) {
                String trimmed = topic.trim();
                if (!trimmed.isEmpty()) {
                    Span topicTag = new Span(trimmed);
                    topicTag.addClassName("repo-topic-tag");
                    topicTags.add(topicTag);
                }
            }
            if (topicTags.getComponentCount() > 0) {
                aboutBody.add(topicTags);
            }
        }

        aboutCard.add(aboutBody);
        rail.add(aboutCard);
        return rail;
    }

    private String option(String select, Enum<?> value) {
        return value == null ? "" : getTranslation("selects." + select + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private Div createInfoRow(LucideIcon icon, String label, Span valueSpan) {
        var iconComponent = icon.create();
        iconComponent.setSize("16px");
        iconComponent.getElement().setAttribute("aria-hidden", "true");

        Span labelSpan = new Span(label);
        labelSpan.addClassName("repo-meta-label");

        valueSpan.addClassName("repo-meta-value");

        Div row = new Div(iconComponent, labelSpan, valueSpan);
        row.addClassName("repo-meta-row");
        return row;
    }
}
