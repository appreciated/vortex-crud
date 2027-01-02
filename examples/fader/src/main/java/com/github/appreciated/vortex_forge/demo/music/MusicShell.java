package com.github.appreciated.vortex_forge.demo.music;

import com.github.appreciated.vortex_forge.demo.music.jooq.tables.records.FavoriteRecord;
import com.github.appreciated.vortex_forge.demo.music.jooq.tables.records.ListenRecord;
import com.github.appreciated.vortex_forge.demo.music.jooq.tables.records.PlaylistEntryRecord;
import com.github.appreciated.vortex_forge.demo.music.jooq.tables.records.PlaylistRecord;
import com.github.appreciated.vortex_forge.demo.music.jooq.tables.records.TrackRecord;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.dnd.DragSource;
import com.vaadin.flow.component.dnd.DropTarget;
import com.vaadin.flow.component.html.*;
import io.github.dr0idbot.vlucide.LucideIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.component.upload.UploadI18N;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.annotation.SpringComponent;
import com.vaadin.flow.spring.annotation.UIScope;
import org.jooq.Condition;
import org.jooq.impl.DSL;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static com.github.appreciated.vortex_forge.demo.music.jooq.Tables.*;
import static io.github.dr0idbot.vlucide.LucideIcon.ARROW_DOWN;
import static io.github.dr0idbot.vlucide.LucideIcon.ARROW_UP;
import static io.github.dr0idbot.vlucide.LucideIcon.CLOCK;
import static io.github.dr0idbot.vlucide.LucideIcon.HEADPHONES;
import static io.github.dr0idbot.vlucide.LucideIcon.HEART;
import static io.github.dr0idbot.vlucide.LucideIcon.LIST;
import static io.github.dr0idbot.vlucide.LucideIcon.MUSIC;
import static io.github.dr0idbot.vlucide.LucideIcon.PENCIL;
import static io.github.dr0idbot.vlucide.LucideIcon.PLAY;
import static io.github.dr0idbot.vlucide.LucideIcon.PLUS;
import static io.github.dr0idbot.vlucide.LucideIcon.SEARCH;
import static io.github.dr0idbot.vlucide.LucideIcon.SHUFFLE;
import static io.github.dr0idbot.vlucide.LucideIcon.TRASH_2;
import static io.github.dr0idbot.vlucide.LucideIcon.UPLOAD;
import static io.github.dr0idbot.vlucide.LucideIcon.USER;
import static io.github.dr0idbot.vlucide.LucideIcon.X;

@SpringComponent
@UIScope
public class MusicShell extends Div implements RouterLayout {
    private static final int PAGE_SIZE = 50;
    private static final int RELEASES = 24;
    private final MusicCatalog db;
    private final PlaylistService playlists;
    private final String listener;
    private final Map<Integer, Integer> likes = new LinkedHashMap<>();
    private final Div playlistLinks = box("playlists");
    private final TextField search = new TextField();
    private final Player player;
    private Div recent;
    private Div likedList;

    record Release(int id, int artistId, String name, String artist, String genre, int cover) {}
    record Song(int id, String title, Release release, String key) {}

    private static String listenerId() {
        var session = VaadinSession.getCurrent();
        if (session.getAttribute("listener") == null) {
            session.setAttribute("listener", UUID.randomUUID().toString());
        }
        return (String) session.getAttribute("listener");
    }

    @org.springframework.beans.factory.annotation.Autowired
    public MusicShell(MusicCatalog db, PlaylistService playlists) {
        this(db, playlists, listenerId());
    }

    MusicShell(MusicCatalog db, PlaylistService playlists, String listener) {
        this.db = db;
        this.playlists = playlists;
        this.listener = listener;
        loadLikes();
        player = new Player(db.songs(DSL.noCondition(), 0, PAGE_SIZE), this::remember);
        addClassName("fader");
        var logo = new Anchor("discover", "");
        logo.add(new Image("logo.png", ""), new Span("FADER"));
        logo.addClassName("logo");
        search.setPlaceholder(getTranslation("music.search-hint"));
        search.setAriaLabel(getTranslation("music.search"));
        search.setPrefixComponent(SEARCH.create());
        search.setClearButtonVisible(true);
        search.addKeyPressListener(Key.ENTER, e -> go("search", search.getValue().strip()));
        var top = box("top", logo, search, action(getTranslation("music.upload"), UPLOAD, this::upload));
        var nav = box("nav", link("discover", getTranslation("route.discover"), HEADPHONES),
                link("library", getTranslation("route.library"), MUSIC),
                link("library?view=likes", getTranslation("music.liked-tracks"), HEART),
                link("library?view=history", getTranslation("music.history"), CLOCK),
                action(getTranslation("music.new-playlist"), PLUS, () -> newPlaylist(null)), playlistLinks);
        refreshPlaylists();
        add(top, nav, player);
    }

    private void loadLikes() {
        likes.clear();
        for (var record : db.favorites.dataStoreInstance().getRecordsFromTableWhereColumnEquals(
                FAVORITE.LISTENER, listener, 0, Integer.MAX_VALUE)) {
            var favorite = (FavoriteRecord) record;
            likes.put(favorite.getTrackId(), favorite.getId());
        }
    }

    static Div box(String css, Component... children) {
        var div = new Div(children);
        div.addClassNames(css.split(" "));
        return div;
    }

    static Button action(String label, LucideIcon icon, Runnable click) {
        var button = new Button(label, icon.create(), e -> click.run());
        button.addClassName("action");
        return button;
    }

    static Button icon(String label, LucideIcon icon, Runnable click) {
        var button = new Button(icon.create(), e -> click.run());
        button.setAriaLabel(label);
        button.setTooltipText(label);
        button.addClassName("icon");
        return button;
    }

    private static Anchor link(String path, String name, LucideIcon icon) {
        var anchor = new Anchor(path, "");
        anchor.add(icon.create(), new Span(name));
        return anchor;
    }

    static Div cover(Release album) {
        return box("art sleeve" + album.cover());
    }

    private void go(String view, Object value) {
        UI.getCurrent().navigate("library", QueryParameters.simple(Map.of("view", view, "q", value.toString())));
    }

    private void enter() {
        loadLikes();
        refreshPlaylists();
        recent = null;
        likedList = null;
        getElement().executeJs("this.querySelector('.vortex-page')?.parentElement.scrollTo(0,0)");
    }

    Component spotlight() {
        enter();
        search.clear();
        var single = db.songs(List.of(1)).getFirst();
        var play = action(getTranslation("music.play-now"), PLAY, () -> player.play(db.songs(DSL.noCondition(), 0, PAGE_SIZE), 0));
        play.addClassName("primary");
        return box("hero", box("banner"), box("intro", new Span(getTranslation("music.featured")),
                new H1(single.title()), new Anchor("library?view=artist&q=1", single.release().artist()),
                box("controls", play, like(single))));
    }

    Component releases() {
        return albums(getTranslation("music.new-releases"), db.releases(DSL.noCondition(), ALBUM.ID.desc(), 0, RELEASES));
    }

    private Div albums(String heading, List<Release> choices) {
        var cards = box("cards");
        for (var album : choices) {
            String url = "library?view=album&q=" + album.id();
            var tile = new Anchor(url, "");
            tile.add(cover(album), new Span(album.name()));
            cards.add(box("tile", tile, new Anchor("library?view=artist&q=" + album.artistId(), album.artist())));
        }
        return box("shelf", new H2(heading), cards);
    }

    private boolean recentFallback;

    Component recent() {
        recent = box("recent");
        recentFallback = true;
        refreshRecent(0);
        return recent;
    }

    private void remember(Song song) {
        var store = db.listens.dataStoreInstance();
        var play = (ListenRecord) store.newInstance();
        play.setListener(listener);
        play.setTrackId(song.id());
        store.insertRecord(play);
        refreshRecent(0);
    }

    private void refreshRecent(int page) {
        if (recent == null) return;
        var history = db.history(listener, page * PAGE_SIZE, PAGE_SIZE + 1);
        recent.removeAll();
        recent.add(history.isEmpty() && recentFallback ? tracks(getTranslation("music.all-tracks"), "all", "", DSL.noCondition(), 0)
                : tracks(getTranslation("music.recently-played"), "history", "", history, page));
    }

    Component library(QueryParameters parameters) {
        enter();
        String view = parameters.getSingleParameter("view").orElse("all");
        String q = parameters.getSingleParameter("q").orElse("");
        int page = parameters.getSingleParameter("page").filter(number -> number.matches("[0-9]{1,6}")).map(Integer::parseInt).orElse(0);
        search.setValue(view.equals("search") ? q : "");
        return switch (view) {
            case "likes" -> {
                likedList = box("liked", likedTracks(page));
                yield likedList;
            }
            case "history" -> {
                recent = box("recent");
                recentFallback = false;
                refreshRecent(page);
                yield recent;
            }
            case "playlist" -> playlist(q);
            case "search" -> results(q, page);
            case "album", "artist" -> {
                int id = q.matches("[0-9]{1,9}") ? Integer.parseInt(q) : 0;
                var condition = view.equals("album") ? ALBUM.ID.eq(id) : ALBUM.ARTIST_ID.eq(id);
                var matches = db.releases(condition, ALBUM.ID.asc(), 0, RELEASES);
                if (matches.isEmpty()) yield new H2(getTranslation("music.release-unavailable"));
                var a = matches.getFirst();
                int count = db.countSongs(condition);
                var info = box("detail", cover(a), box("credits", new Span(a.genre()),
                        new H1(view.equals("album") ? a.name() : a.artist()),
                        view.equals("album") ? new Anchor("library?view=artist&q=" + a.artistId(), a.artist())
                                : new Span(getTranslation("music.track-count", count)),
                        action(getTranslation("music.play-all"), PLAY, () -> player.play(db.songs(condition, 0, PAGE_SIZE), 0))));
                var detail = box("collection", info, tracks(getTranslation("music.tracks"), view, q, condition, page));
                if (view.equals("artist")) detail.add(albums(getTranslation("music.releases"), matches));
                yield detail;
            }
            default -> box("catalog", tracks(getTranslation("route.library"), "all", "", DSL.noCondition(), page), releases());
        };
    }

    private Component results(String q, int page) {
        var result = box("results", new H1(getTranslation("music.search-results")));
        boolean fuzzy = q.length() >= 3;
        var album = ALBUM.TITLE.containsIgnoreCase(q).or(ALBUM.GENRE.containsIgnoreCase(q));
        if (fuzzy) {
            album = album.or(DSL.condition("{0} <% {1}", DSL.val(q), ALBUM.TITLE))
                    .or(DSL.condition("{0} <% {1}", DSL.val(q), ALBUM.GENRE));
        }
        if (page == 0) {
            var artists = box("artists");
            db.artistsNamed(q, RELEASES).forEach((id, artist) -> artists.add(link("library?view=artist&q=" + id, artist, USER)));
            if (artists.getComponentCount() > 0) result.add(new H2(getTranslation("music.artists")), artists);
            var albums = db.releases(album, ALBUM.ID.asc(), 0, RELEASES);
            if (!albums.isEmpty()) result.add(albums(getTranslation("music.albums"), albums));
        }
        var trackMatch = album.or(TRACK.TITLE.containsIgnoreCase(q)).or(ARTIST.NAME.containsIgnoreCase(q));
        if (fuzzy) {
            trackMatch = trackMatch.or(DSL.condition("{0} <% {1}", DSL.val(q), TRACK.TITLE))
                    .or(DSL.condition("{0} <% {1}", DSL.val(q), ARTIST.NAME));
        }
        var songs = db.songs(trackMatch, page * PAGE_SIZE, PAGE_SIZE + 1);
        if (!songs.isEmpty()) result.add(tracks(getTranslation("music.tracks"), "search", q, songs, page));
        if (result.getComponentCount() == 1) result.add(new Paragraph(getTranslation("music.no-matches")));
        return result;
    }

    private Div likedTracks(int page) {
        return tracks(getTranslation("music.liked-tracks"), "likes", "", TRACK.ID.in(List.copyOf(likes.keySet())), page);
    }

    private Button like(Song song) {
        var button = icon(getTranslation("music.like", song.title()), HEART, () -> {
            var store = db.favorites.dataStoreInstance();
            if (likes.containsKey(song.id())) {
                store.deleteRecordById(likes.get(song.id()));
            } else {
                var favorite = (FavoriteRecord) store.newInstance();
                favorite.setListener(listener);
                favorite.setTrackId(song.id());
                store.insertRecord(favorite);
            }
            loadLikes();
            updateLikes(this, song.id());
            if (likedList != null) {
                likedList.removeAll();
                likedList.add(likedTracks(0));
            }
        });
        button.addClassName("like-" + song.id());
        button.getElement().setAttribute("aria-pressed", String.valueOf(likes.containsKey(song.id())));
        return button;
    }

    private void updateLikes(Component root, int track) {
        if (root instanceof Button b && b.hasClassName("like-" + track)) {
            b.getElement().setAttribute("aria-pressed", String.valueOf(likes.containsKey(track)));
        }
        root.getChildren().forEach(child -> updateLikes(child, track));
    }

    private Div tracks(String title, String view, String q, Condition condition, int page) {
        return tracks(title, view, q, db.songs(condition, page * PAGE_SIZE, PAGE_SIZE + 1), page);
    }

    /** @param found one more than fits on the page if there is another one */
    private Div tracks(String title, String view, String q, List<Song> found, int page) {
        var rows = tracks(title, found.stream().limit(PAGE_SIZE).toList());
        var pages = box("controls");
        if (page > 0) pages.add(pageLink(getTranslation("music.previous-page"), view, q, page - 1));
        if (found.size() > PAGE_SIZE) pages.add(pageLink(getTranslation("music.next-page"), view, q, page + 1));
        if (pages.getComponentCount() > 0) rows.add(pages);
        return rows;
    }

    private static Anchor pageLink(String label, String view, String q, int page) {
        return new Anchor("library?" + QueryParameters.simple(
                Map.of("view", view, "q", q, "page", String.valueOf(page))).getQueryString(), label);
    }

    private Div tracks(String title, List<Song> items) {
        var rows = box("tracks", new H2(title));
        for (int i = 0; i < items.size(); i++) rows.add(row(items, i));
        if (items.isEmpty()) rows.add(new Paragraph(getTranslation("music.no-tracks")));
        return rows;
    }

    private Div row(List<Song> items, int index) {
        var song = items.get(index);
        var a = song.release();
        return box("track", icon(getTranslation("music.play", song.title()), PLAY, () -> player.play(items, index)),
                cover(a), box("names", new Span(song.title()), new Anchor("library?view=artist&q=" + a.artistId(), a.artist())),
                new Anchor("library?view=album&q=" + a.id(), a.name()),
                like(song), icon(getTranslation("music.add-to-playlist", song.title()), PLUS, () -> choosePlaylist(song)));
    }

    private List<PlaylistRecord> playlists() {
        return playlists.playlists(listener);
    }

    private void refreshPlaylists() {
        playlistLinks.removeAll();
        playlists().forEach(p -> playlistLinks.add(link("library?view=playlist&q=" + p.getId(), p.getName(), LIST)));
    }

    private void newPlaylist(Song initial) {
        nameDialog(getTranslation("music.new-playlist"), "", getTranslation("music.create"),
                name -> go("playlist", playlists.create(listener, name, initial == null ? null : initial.id())));
    }

    private void nameDialog(String title, String current, String confirm, Consumer<String> onConfirm) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(title);
        TextField name = new TextField(getTranslation("music.playlist-name"));
        name.setValue(current);
        name.setMaxLength(60);
        name.setAutofocus(true);
        dialog.add(name);
        var save = new Button(confirm, e -> {
            if (name.getValue().isBlank()) {
                name.setInvalid(true);
                return;
            }
            dialog.close();
            onConfirm.accept(name.getValue().strip());
        });
        save.addClickShortcut(Key.ENTER);
        dialog.getFooter().add(new Button(getTranslation("button.cancel.title"), e -> dialog.close()), save);
        dialog.open();
    }

    private void choosePlaylist(Song song) {
        var lists = playlists();
        if (lists.isEmpty()) {
            newPlaylist(song);
            return;
        }
        var dialog = new Dialog();
        dialog.setHeaderTitle(getTranslation("music.add-to", song.title()));
        var options = box("choices");
        for (var p : lists) {
            options.add(action(p.getName(), LIST, () -> {
                playlists.append(listener, p.getId(), song.id());
                dialog.close();
                go("playlist", p.getId());
            }));
        }
        options.add(action(getTranslation("music.new-playlist"), PLUS, () -> {
            dialog.close();
            newPlaylist(song);
        }));
        dialog.add(options);
        dialog.open();
    }

    private Component playlist(String key) {
        var owned = playlists().stream().filter(p -> p.getId().toString().equals(key)).findFirst();
        if (owned.isEmpty()) return new H2(getTranslation("music.playlist-unavailable"));
        int playlist = owned.get().getId();
        var panel = box("tracks");
        fillPlaylist(panel, playlist, owned.get().getName());
        return panel;
    }

    private void fillPlaylist(Div panel, int playlist, String name) {
        panel.removeAll();
        var rows = playlists.entries(listener, playlist);
        var items = db.songs(rows.stream().map(PlaylistEntryRecord::getTrackId).toList());
        var controls = box("controls", action(getTranslation("music.rename"), PENCIL, () -> nameDialog(getTranslation("music.rename-playlist"), name, getTranslation("music.rename"), renamed -> {
            playlists.rename(listener, playlist, renamed);
            refreshPlaylists();
            fillPlaylist(panel, playlist, renamed);
        })), action(getTranslation("music.delete"), TRASH_2, () -> confirmDelete(playlist, name)));
        panel.add(new H1(name), controls);
        if (rows.isEmpty()) {
            var browse = new Anchor("library", getTranslation("music.browse"));
            browse.addClassName("browse-link");
            panel.add(new Paragraph(getTranslation("music.empty-playlist")), browse);
            return;
        }
        controls.addComponentAsFirst(action(getTranslation("music.shuffle"), SHUFFLE, () -> {
            var shuffled = new ArrayList<>(items);
            Collections.shuffle(shuffled);
            player.play(shuffled, 0);
        }));
        controls.addComponentAsFirst(action(getTranslation("music.play-playlist"), PLAY, () -> player.play(items, 0)));
        Runnable refresh = () -> fillPlaylist(panel, playlist, name);
        for (int i = 0; i < rows.size(); i++) {
            int target = i;
            var entry = rows.get(i);
            var row = row(items, i);
            var up = icon(getTranslation("music.move-up"), ARROW_UP, () -> move(playlist, entry.getId(), rows.get(target - 1).getId(), refresh));
            up.setEnabled(i > 0);
            var down = icon(getTranslation("music.move-down"), ARROW_DOWN, () -> move(playlist, entry.getId(), rows.get(target + 1).getId(), refresh));
            down.setEnabled(i < rows.size() - 1);
            row.add(up, down, icon(getTranslation("music.remove-from-playlist"), X, () -> {
                playlists.remove(listener, playlist, entry.getId());
                refresh.run();
            }));
            row.addClassName("sortable");
            DragSource.create(row).setDragData(entry.getId());
            DropTarget.create(row).addDropListener(e -> e.getDragData().ifPresent(source -> {
                if (source instanceof Integer id) move(playlist, id, entry.getId(), refresh);
            }));
            panel.add(row);
        }
    }

    private void confirmDelete(int playlist, String name) {
        var dialog = new ConfirmDialog(getTranslation("music.delete-playlist", name), getTranslation("music.delete-hint"), getTranslation("music.delete"), e -> {
            playlists.delete(listener, playlist);
            UI.getCurrent().navigate("library");
        });
        dialog.setCancelable(true);
        dialog.setCancelText(getTranslation("button.cancel.title"));
        dialog.open();
    }

    private void move(int playlistId, int entryId, int targetId, Runnable refresh) {
        playlists.move(listener, playlistId, entryId, targetId);
        refresh.run();
    }

    private void upload() {
        var dialog = new Dialog();
        dialog.setHeaderTitle(getTranslation("music.upload-title"));
        var title = new TextField(getTranslation("music.track-title"));
        title.setMaxLength(100);
        var album = new ComboBox<Release>(getTranslation("music.release"));
        album.setItems(query -> db.releases(ALBUM.TITLE.containsIgnoreCase(query.getFilter().orElse(""))
                .or(ARTIST.NAME.containsIgnoreCase(query.getFilter().orElse(""))), ALBUM.ID.asc(), query.getOffset(), query.getLimit()).stream());
        album.setItemLabelGenerator(a -> a.artist() + " · " + a.name());
        album.setValue(db.releases(DSL.noCondition(), ALBUM.ID.asc(), 0, 1).getFirst());
        var upload = new Upload(new AudioFiles(getTranslation("music.upload-invalid")).createUploadHandler(key -> {
            if (title.getValue().isBlank() || album.isEmpty()) return;
            var store = db.tracks.dataStoreInstance();
            var track = (TrackRecord) store.newInstance();
            track.setTitle(title.getValue().strip());
            track.setAlbumId(album.getValue().id());
            track.setAudioKey(key);
            store.insertRecord(track);
            dialog.close();
            go("album", album.getValue().id());
        }));
        upload.setAcceptedFileTypes(".wav", ".mp3");
        upload.setMaxFileSize(AudioFiles.MAX_BYTES);
        upload.setMaxFiles(1);
        var uploadI18n = new UploadI18N();
        uploadI18n.setAddFiles(new UploadI18N.AddFiles().setOne(getTranslation("music.upload-choose")));
        uploadI18n.setDropFiles(new UploadI18N.DropFiles().setOne(getTranslation("music.upload-drop")));
        upload.setI18n(uploadI18n);
        upload.setEnabled(false);
        Runnable validate = () -> upload.setEnabled(!title.getValue().isBlank() && album.getValue() != null);
        title.setValueChangeMode(com.vaadin.flow.data.value.ValueChangeMode.EAGER);
        title.addValueChangeListener(e -> validate.run());
        album.addValueChangeListener(e -> validate.run());
        upload.addFileRejectedListener(e -> Notification.show(e.getErrorMessage()));
        dialog.add(box("choices", title, album, new Span(getTranslation("music.upload-hint")), upload));
        dialog.getFooter().add(new Button(getTranslation("button.cancel.title"), e -> dialog.close()));
        dialog.open();
    }
}
