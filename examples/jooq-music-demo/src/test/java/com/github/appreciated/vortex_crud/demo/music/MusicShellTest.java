package com.github.appreciated.vortex_crud.demo.music;

import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.router.QueryParameters;
import org.jooq.TableField;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.github.appreciated.vortex_crud.demo.music.jooq.Tables.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:file:music_test?mode=memory&cache=shared")
class MusicShellTest {
    @Autowired MusicCatalog db;
    @Autowired ReflectionService<TableField<?, ?>> fields;

    @Test
    void playlistOrderingAndRemovalUseEntryIdentityAndRespectOwnership() {
        var lists = db.playlists.dataStoreInstance();
        var list = lists.newInstance();
        fields.setValue(list, PLAYLIST.LISTENER, "alex");
        fields.setValue(list, PLAYLIST.NAME, "Night drive");
        int id = Integer.parseInt(lists.insertRecord(list).toString());
        var entries = db.entries.dataStoreInstance();
        int rank = 0;
        for (int track : List.of(1, 2, 1)) {
            var entry = entries.newInstance();
            fields.setValue(entry, PLAYLIST_ENTRY.PLAYLIST_ID, id);
            fields.setValue(entry, PLAYLIST_ENTRY.TRACK_ID, track);
            fields.setValue(entry, PLAYLIST_ENTRY.POSITION, rank++);
            entries.insertRecord(entry);
        }
        var link = QueryParameters.simple(Map.of("view", "playlist", "q", String.valueOf(id)));
        assertTrue(buttons(new MusicShell(db, fields, "sam").library(link), "Move up").isEmpty());
        var page = new MusicShell(db, fields, "alex").library(link);
        buttons(page, "Move up").get(2).click();
        assertEquals(List.of(1, 1, 2), order(id));
        buttons(page, "Remove from playlist").getFirst().click();
        assertEquals(List.of(1, 2), order(id));
        assertNotNull(db.tracks.dataStoreInstance().getRecordById(1));
    }

    @Test
    void searchLikesAndPlayerPersistAcrossSections() {
        var shell = new MusicShell(db, fields, "mira");
        var player = shell.getChildren().filter(Player.class::isInstance).findFirst().orElseThrow();
        var page = shell.library(QueryParameters.simple(Map.of("view", "search", "q", "quartet")));
        buttons(page, "Like Side Street").getFirst().click();
        buttons(page, "Play Side Street").getFirst().click();
        var likes = QueryParameters.simple(Map.of("view", "likes"));
        assertEquals(1, buttons(shell.library(likes), "Play Side Street").size());
        assertTrue(buttons(new MusicShell(db, fields, "sam").library(likes), "Play Side Street").isEmpty());
        assertSame(player, shell.getChildren().filter(Player.class::isInstance).findFirst().orElseThrow());
        assertEquals("audio/2.wav", player.getElement().getChild(2).getAttribute("src"));
    }

    private List<Object> order(int id) {
        return db.entries.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                PLAYLIST_ENTRY.PLAYLIST_ID, id, PLAYLIST_ENTRY.POSITION, 0, 10).stream()
                .map(row -> fields.getValue(row, PLAYLIST_ENTRY.TRACK_ID)).toList();
    }

    private static List<Button> buttons(Component root, String label) {
        return components(root).filter(Button.class::isInstance).map(Button.class::cast)
                .filter(b -> label.equals(b.getElement().getAttribute("aria-label"))).toList();
    }

    private static Stream<Component> components(Component parent) {
        return Stream.concat(Stream.of(parent), parent.getChildren().flatMap(MusicShellTest::components));
    }
}
