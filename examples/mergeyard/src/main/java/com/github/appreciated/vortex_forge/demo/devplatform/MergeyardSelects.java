package com.github.appreciated.vortex_forge.demo.devplatform;

import com.github.appreciated.vortex_forge.core.config.model.Selects;
import com.github.appreciated.vortex_forge.demo.devplatform.enums.IssueState;
import com.github.appreciated.vortex_forge.demo.devplatform.enums.PipelineStatus;
import com.github.appreciated.vortex_forge.demo.devplatform.enums.Priority;
import com.github.appreciated.vortex_forge.demo.devplatform.enums.PullRequestState;
import com.github.appreciated.vortex_forge.demo.devplatform.enums.RepositoryVisibility;
import com.github.appreciated.vortex_forge.core.ui.icons.VortexIconSet;
import io.github.dr0idbot.vlucide.LucideIcon;

import java.util.LinkedHashMap;
import java.util.Map;

/** Select option registries and icon set for Mergeyard. */
final class MergeyardSelects {

    private MergeyardSelects() {
    }

    static Map<String, LinkedHashMap<?, String>> selectOptions() {
        var repositoryVisibilities = Selects.fromEnum(RepositoryVisibility.class, "selects.repository-visibility");
        var issueStates = Selects.fromEnum(IssueState.class, "selects.issue-state");
        var pullRequestStates = Selects.fromEnum(PullRequestState.class, "selects.pull-request-state");
        var priorities = Selects.fromEnum(Priority.class, "selects.priority");
        var pipelineStatuses = Selects.fromEnum(PipelineStatus.class, "selects.pipeline-status");

        LinkedHashMap<String, String> repositoryPermissions = new LinkedHashMap<>();
        repositoryPermissions.put("admin", "selects.repository-permissions.admin");
        repositoryPermissions.put("write", "selects.repository-permissions.write");
        repositoryPermissions.put("read", "selects.repository-permissions.read");

        LinkedHashMap<String, String> organizationRoles = new LinkedHashMap<>();
        organizationRoles.put("owner", "selects.organization-roles.owner");
        organizationRoles.put("admin", "selects.organization-roles.admin");
        organizationRoles.put("member", "selects.organization-roles.member");

        LinkedHashMap<Integer, String> yesNo = new LinkedHashMap<>();
        yesNo.put(0, "selects.yes-no.no");
        yesNo.put(1, "selects.yes-no.yes");

        LinkedHashMap<String, String> customFieldEntityTypes = new LinkedHashMap<>();
        customFieldEntityTypes.put("repository", "selects.custom-field-entity-types.repository");
        customFieldEntityTypes.put("organization", "selects.custom-field-entity-types.organization");
        customFieldEntityTypes.put("issue", "selects.custom-field-entity-types.issue");
        customFieldEntityTypes.put("pull_request", "selects.custom-field-entity-types.pull_request");
        customFieldEntityTypes.put("milestone", "selects.custom-field-entity-types.milestone");

        LinkedHashMap<String, String> customFieldTypes = new LinkedHashMap<>();
        customFieldTypes.put("text", "selects.custom-field-types.text");
        customFieldTypes.put("textarea", "selects.custom-field-types.textarea");
        customFieldTypes.put("number", "selects.custom-field-types.number");
        customFieldTypes.put("date", "selects.custom-field-types.date");
        customFieldTypes.put("select", "selects.custom-field-types.select");
        customFieldTypes.put("multiselect", "selects.custom-field-types.multiselect");
        customFieldTypes.put("checkbox", "selects.custom-field-types.checkbox");

        LinkedHashMap<String, String> milestoneStates = new LinkedHashMap<>();
        milestoneStates.put("open", "selects.milestone-state.open");
        milestoneStates.put("closed", "selects.milestone-state.closed");

        Map<String, LinkedHashMap<?, String>> all = new LinkedHashMap<>();
        all.put("repository-visibility", repositoryVisibilities);
        all.put("issue-state", issueStates);
        all.put("pull-request-state", pullRequestStates);
        all.put("milestone-state", milestoneStates);
        all.put("priority", priorities);
        all.put("pipeline-status", pipelineStatuses);
        all.put("repository-permissions", repositoryPermissions);
        all.put("organization-roles", organizationRoles);
        all.put("yes-no", yesNo);
        all.put("custom-field-entity-types", customFieldEntityTypes);
        all.put("custom-field-types", customFieldTypes);
        return all;
    }

    static VortexIconSet iconSet() {
        return icon -> switch (icon) {
            case SEARCH -> LucideIcon.SEARCH.create();
            case BELL -> LucideIcon.BELL.create();
            case THEME_DARK -> LucideIcon.MOON.create();
            case THEME_LIGHT -> LucideIcon.SUN.create();
            case BACK -> LucideIcon.ARROW_LEFT.create();
            case PREVIOUS -> LucideIcon.CHEVRON_LEFT.create();
            case NEXT -> LucideIcon.CHEVRON_RIGHT.create();
            case ADD -> LucideIcon.PLUS.create();
            case DELETE -> LucideIcon.TRASH_2.create();
            case PREVIEW -> LucideIcon.EYE.create();
            case PLAY -> LucideIcon.PLAY.create();
            case DOWNLOAD -> LucideIcon.DOWNLOAD.create();
            case EDIT -> LucideIcon.PENCIL.create();
            case SAVE -> LucideIcon.CHECK.create();
            case CANCEL -> LucideIcon.X.create();
            case ACCESS_DENIED -> LucideIcon.BAN.create();
            case HOME -> LucideIcon.HOUSE.create();
        };
    }
}
