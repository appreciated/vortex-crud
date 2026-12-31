package com.github.appreciated.vortex_forge.demo.projectmanagement;

import com.github.appreciated.vortex_forge.core.config.model.StoryMapRoute;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormElement;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqFormRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqStoryMapRoute;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqReferenceField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqSelectField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqTextAreaField;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.fields.JooqTextField;
import io.github.dr0idbot.vlucide.LucideIcon;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.impl.TableImpl;

import java.util.List;
import java.util.Map;

import static com.github.appreciated.vortex_forge.demo.projectmanagement.jooq.Tables.*;

final class ShopperJourney {
    private ShopperJourney() {}

    static StoryMapRoute<TableRecord<?>, TableField<?, ?>, TableImpl<?>> route(DSLContext dsl) {
        var activities = new JooqDataStore<>(STORY_ACTIVITY.getRecordType(), dsl);
        var releases = new JooqDataStore<>(STORY_RELEASE.getRecordType(), dsl);
        var stories = JooqDataStoreConfig.of(USER_STORY)
                .dataStoreInstance(new JooqDataStore<>(USER_STORY.getRecordType(), dsl))
                .fields(Map.of(
                        USER_STORY.TITLE, JooqTextField.builder().required(true).build(),
                        USER_STORY.DESCRIPTION, JooqTextAreaField.builder().build(),
                        USER_STORY.STATUS, JooqSelectField.builder().required(true).values("workflow-status").build(),
                        USER_STORY.ACTIVITY_ID, JooqReferenceField.builder().dataStore(activities)
                                .field(USER_STORY.ACTIVITY_ID).searchField(STORY_ACTIVITY.TITLE).children(List.of(STORY_ACTIVITY.TITLE)).build(),
                        USER_STORY.RELEASE_ID, JooqReferenceField.builder().dataStore(releases)
                                .field(USER_STORY.RELEASE_ID).searchField(STORY_RELEASE.TITLE).children(List.of(STORY_RELEASE.TITLE)).build()))
                .build();
        var storyForm = JooqFormRoute.builder().titleField(USER_STORY.TITLE)
                .fields(List.of(
                        JooqFormElement.of(USER_STORY.TITLE, "route.tasks.labels.title").span(2).build(),
                        JooqFormElement.of(USER_STORY.DESCRIPTION, "route.tasks.labels.description").span(2).build(),
                        JooqFormElement.of(USER_STORY.ACTIVITY_ID, "route.story-map.activity").build(),
                        JooqFormElement.of(USER_STORY.RELEASE_ID, "route.story-map.release").build(),
                        JooqFormElement.of(USER_STORY.STATUS, "route.tasks.labels.status").build()))
                .build();

        return JooqStoryMapRoute.builder()
                .title("route.story-map.title")
                .iconFactory(LucideIcon.MAP::create)
                .hiddenInMenu(true)
                .dataStoreConfig(stories)
                .backboneDataStoreConfig(JooqDataStoreConfig.of(STORY_ACTIVITY).dataStoreInstance(activities).fields(Map.of()).build())
                .sliceDataStoreConfig(JooqDataStoreConfig.of(STORY_RELEASE).dataStoreInstance(releases).fields(Map.of()).build())
                .backboneTitleField(STORY_ACTIVITY.TITLE)
                .sliceTitleField(STORY_RELEASE.TITLE)
                .columnField(USER_STORY.ACTIVITY_ID)
                .rowField(USER_STORY.RELEASE_ID)
                .titleField(USER_STORY.TITLE)
                .descriptionField(USER_STORY.DESCRIPTION)
                .badgeField(USER_STORY.STATUS)
                .searchField(USER_STORY.TITLE)
                .form(storyForm)
                .build();
    }
}
