package com.github.appreciated.vortex_crud.demo.music;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import com.vaadin.flow.server.VaadinService;
import com.github.appreciated.vortex_crud.core.service.TranslationService;
import org.springframework.test.context.ContextConfiguration;
import com.github.appreciated.vortex_crud.ui_test_base.OwnDatabase;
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

@ContextConfiguration(initializers = OwnDatabase.class)
@SpringBootTest
class MusicShellTest {
    @Autowired MusicCatalog db;
    @Autowired ReflectionService<TableField<?, ?>> fields;
    @Autowired PlaylistService playlists;
    @Autowired TranslationService translations;

    /** Vaadin only keeps a weak reference to the current service. */
    private final VaadinService service = mock(VaadinService.class, RETURNS_DEEP_STUBS);

    @BeforeEach
    void translateTexts() {
        when(service.getInstantiator().getI18NProvider()).thenReturn(translations);
        VaadinService.setCurrent(service);
    }

    @AfterEach
    void stopTranslating() {
        VaadinService.setCurrent(null);
    }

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
        var original = playlists.entries("alex", id);
        playlists.move("sam", id, original.getLast().getId(), original.getFirst().getId());
        assertEquals(List.of(1, 2, 1), order(id));
        assertTrue(buttons(new MusicShell(db, playlists, "sam").library(link), "Move up").isEmpty());
        var page = new MusicShell(db, playlists, "alex").library(link);
        buttons(page, "Move up").get(2).click();
        assertEquals(List.of(1, 1, 2), order(id));
        buttons(page, "Remove from playlist").getFirst().click();
        assertEquals(List.of(1, 2), order(id));
        assertNotNull(db.tracks.dataStoreInstance().getRecordById(1));
    }

    @Test
    void onlyTheOwnerCanRenameAndDeleteAPlaylist() {
        int id = playlists.create("kim", "Draft", 1);
        playlists.rename("sam", id, "Taken over");
        playlists.delete("sam", id);
        assertEquals("Draft", playlists.playlists("kim").getFirst().getName());

        playlists.rename("kim", id, "Morning run");
        assertEquals("Morning run", playlists.playlists("kim").getFirst().getName());
        playlists.delete("kim", id);
        assertTrue(playlists.playlists("kim").isEmpty());
        assertTrue(order(id).isEmpty());
        assertNotNull(db.tracks.dataStoreInstance().getRecordById(1));
    }

    @Test
    void creatingAPlaylistRollsBackWhenItsFirstTrackCannotBeAdded() {
        assertThrows(org.springframework.dao.DataIntegrityViolationException.class,
                () -> playlists.create("rollback-listener", "Failed playlist", Integer.MAX_VALUE));
        assertTrue(playlists.playlists("rollback-listener").isEmpty());
    }

    @Test
    void searchLikesAndPlayerPersistAcrossSections() {
        var shell = new MusicShell(db, playlists, "mira");
        var player = shell.getChildren().filter(Player.class::isInstance).findFirst().orElseThrow();
        var page = shell.library(QueryParameters.simple(Map.of("view", "search", "q", "quartet")));
        buttons(page, "Like Side Street").getFirst().click();
        buttons(page, "Play Side Street").getFirst().click();
        var likes = QueryParameters.simple(Map.of("view", "likes"));
        assertEquals(1, buttons(shell.library(likes), "Play Side Street").size());
        assertTrue(buttons(new MusicShell(db, playlists, "sam").library(likes), "Play Side Street").isEmpty());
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
