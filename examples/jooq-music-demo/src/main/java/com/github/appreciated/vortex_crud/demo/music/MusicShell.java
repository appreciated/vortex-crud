package com.github.appreciated.vortex_crud.demo.music;

import com.github.appreciated.vortex_crud.demo.music.jooq.tables.records.AlbumRecord;
import com.github.appreciated.vortex_crud.demo.music.jooq.tables.records.ArtistRecord;
import com.github.appreciated.vortex_crud.demo.music.jooq.tables.records.FavoriteRecord;
import com.github.appreciated.vortex_crud.demo.music.jooq.tables.records.ListenRecord;
import com.github.appreciated.vortex_crud.demo.music.jooq.tables.records.PlaylistRecord;
import com.github.appreciated.vortex_crud.demo.music.jooq.tables.records.TrackRecord;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.dnd.DragSource;
import com.vaadin.flow.component.dnd.DropTarget;
import com.vaadin.flow.component.html.*;
import io.github.dr0idbot.vlucide.LucideIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.router.QueryParameters;
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.spring.annotation.SpringComponent;
import com.vaadin.flow.spring.annotation.UIScope;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static com.github.appreciated.vortex_crud.demo.music.jooq.Tables.*;
import static io.github.dr0idbot.vlucide.LucideIcon.ARROW_DOWN;
import static io.github.dr0idbot.vlucide.LucideIcon.ARROW_UP;
import static io.github.dr0idbot.vlucide.LucideIcon.CLOCK;
import static io.github.dr0idbot.vlucide.LucideIcon.HEADPHONES;
import static io.github.dr0idbot.vlucide.LucideIcon.HEART;
import static io.github.dr0idbot.vlucide.LucideIcon.LIST;
import static io.github.dr0idbot.vlucide.LucideIcon.MUSIC;
import static io.github.dr0idbot.vlucide.LucideIcon.PLAY;
import static io.github.dr0idbot.vlucide.LucideIcon.PLUS;
import static io.github.dr0idbot.vlucide.LucideIcon.SEARCH;
import static io.github.dr0idbot.vlucide.LucideIcon.UPLOAD;
import static io.github.dr0idbot.vlucide.LucideIcon.USER;
import static io.github.dr0idbot.vlucide.LucideIcon.X;

@SpringComponent
@UIScope
public class MusicShell extends Div implements RouterLayout {
    private final MusicCatalog db;
    private final PlaylistService playlists;
    private final String listener;
    private final Map<Integer, Release> releases = new LinkedHashMap<>();
    private final Map<Integer, Song> songs = new LinkedHashMap<>();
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
        loadCatalog();
        player = new Player(List.copyOf(songs.values()), this::remember);
        addClassName("fader");
        var logo = new Anchor("discover", "");
        logo.add(new Image("logo.png", ""), new Span("FADER"));
        logo.addClassName("logo");
        search.setPlaceholder("Search tracks, artists, albums");
        search.setAriaLabel("Search music");
        search.setPrefixComponent(SEARCH.create());
        search.setClearButtonVisible(true);
        search.addKeyPressListener(Key.ENTER, e -> go("search", search.getValue().strip()));
        var top = box("top", logo, search, action("Upload", UPLOAD, this::upload));
        var nav = box("nav", link("discover", "Discover", HEADPHONES),
                link("library", "Library", MUSIC),
                link("library?view=likes", "Liked tracks", HEART),
                link("library?view=history", "History", CLOCK),
                action("New playlist", PLUS, () -> newPlaylist(null)), playlistLinks);
        refreshPlaylists();
        add(top, nav, player);
    }

    private void loadCatalog() {
        var artists = new LinkedHashMap<Integer, String>();
        for (var record : db.artists.dataStoreInstance().getRecordsFromTable(0, Integer.MAX_VALUE)) {
            var artist = (ArtistRecord) record;
            artists.put(artist.getId(), artist.getName());
        }
        for (var record : db.albums.dataStoreInstance().getRecordsFromTable(0, Integer.MAX_VALUE)) {
            var album = (AlbumRecord) record;
            int artist = album.getArtistId();
            releases.put(album.getId(), new Release(album.getId(), artist, album.getTitle(),
                    artists.get(artist), album.getGenre(), album.getCover()));
        }
        for (var record : db.tracks.dataStoreInstance().getRecordsFromTable(0, Integer.MAX_VALUE)) {
            var track = (TrackRecord) record;
            songs.put(track.getId(), new Song(track.getId(), track.getTitle(),
                    releases.get(track.getAlbumId()), track.getAudioKey()));
        }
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
        loadCatalog();
        refreshPlaylists();
        recent = null;
        likedList = null;
        getElement().executeJs("this.querySelector('.vortex-page')?.parentElement.scrollTo(0,0)");
    }

    Component spotlight() {
        enter();
        search.clear();
        var single = songs.get(1);
        var play = action("Play now", PLAY, () -> player.play(List.copyOf(songs.values()), 0));
        play.addClassName("primary");
        return box("hero", box("banner"), box("intro", new Span("FEATURED SINGLE   /   01"),
                new H1(single.title()), new Anchor("library?view=artist&q=1", single.release().artist()),
                box("controls", play, like(single))));
    }

    Component releases() {
        return albums("New releases", List.copyOf(releases.values()));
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

    Component recent() {
        recent = box("recent");
        refreshRecent();
        return recent;
    }

    private void remember(Song song) {
        var store = db.listens.dataStoreInstance();
        var play = (ListenRecord) store.newInstance();
        play.setListener(listener);
        play.setTrackId(song.id());
        store.insertRecord(play);
        refreshRecent();
    }

    private List<Song> history() {
        return db.listens.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                        LISTEN.LISTENER, listener, LISTEN.ID, 0, Integer.MAX_VALUE).reversed().stream()
                .map(ListenRecord.class::cast).map(row -> songs.get(row.getTrackId())).distinct().toList();
    }

    private void refreshRecent() {
        if (recent == null) return;
        var history = history();
        recent.removeAll();
        recent.add(history.isEmpty() ? tracks("All tracks", List.copyOf(songs.values()))
                : tracks("Recently played", history));
    }

    Component library(QueryParameters parameters) {
        enter();
        String view = parameters.getSingleParameter("view").orElse("all");
        String q = parameters.getSingleParameter("q").orElse("");
        search.setValue(view.equals("search") ? q : "");
        var all = List.copyOf(songs.values());
        return switch (view) {
            case "likes" -> {
                likedList = box("liked", tracks("Liked tracks", favorites()));
                yield likedList;
            }
            case "history" -> {
                recent = box("recent", tracks("Recently played", history()));
                yield recent;
            }
            case "playlist" -> playlist(q);
            case "search" -> results(q.toLowerCase(Locale.ROOT));
            case "album", "artist" -> {
                var matches = releases.values().stream().filter(a ->
                        String.valueOf(view.equals("album") ? a.id() : a.artistId()).equals(q)).toList();
                if (matches.isEmpty()) yield new H2("Release unavailable");
                var a = matches.getFirst();
                var list = all.stream().filter(s -> matches.contains(s.release())).toList();
                var info = box("detail", cover(a), box("credits", new Span(a.genre()),
                        new H1(view.equals("album") ? a.name() : a.artist()),
                        view.equals("album") ? new Anchor("library?view=artist&q=" + a.artistId(), a.artist())
                                : new Span(list.size() == 1 ? "1 track" : list.size() + " tracks"),
                        action("Play all", PLAY, () -> player.play(list, 0))));
                var detail = box("collection", info, tracks("Tracks", list));
                if (view.equals("artist")) detail.add(albums("Releases", matches));
                yield detail;
            }
            default -> box("catalog", tracks("Library", all), releases());
        };
    }

    private Component results(String q) {
        var result = box("results", new H1("Search results"));
        var artists = box("artists");
        var matches = new LinkedHashMap<Integer, String>();
        releases.values().stream().filter(a -> matches(a.artist(), q))
                .forEach(a -> matches.put(a.artistId(), a.artist()));
        matches.forEach((id, artist) -> artists.add(link("library?view=artist&q=" + id, artist, USER)));
        if (artists.getComponentCount() > 0) result.add(new H2("Artists"), artists);
        var albums = releases.values().stream().filter(a -> matches(a.name(), q) || matches(a.genre(), q)).toList();
        if (!albums.isEmpty()) result.add(albums("Albums", albums));
        var songsFound = songs.values().stream().filter(s -> matches(s.title(), q)
                || matches(s.release().artist(), q) || albums.contains(s.release())).toList();
        if (!songsFound.isEmpty()) result.add(tracks("Tracks", songsFound));
        if (result.getComponentCount() == 1) result.add(new Paragraph("No matches. Try an artist, track or genre."));
        return result;
    }

    private static boolean matches(String text, String q) {
        return text.toLowerCase(Locale.ROOT).contains(q);
    }

    private List<Song> favorites() {
        return songs.values().stream().filter(s -> likes.containsKey(s.id())).toList();
    }

    private Button like(Song song) {
        var button = icon("Like " + song.title(), HEART, () -> {
            var store = db.favorites.dataStoreInstance();
            if (likes.containsKey(song.id())) {
                store.deleteRecordById(likes.get(song.id()));
            } else {
                var favorite = (FavoriteRecord) store.newInstance();
                favorite.setListener(listener);
                favorite.setTrackId(song.id());
                store.insertRecord(favorite);
            }
            loadCatalog();
            updateLikes(this, song.id());
            if (likedList != null) {
                likedList.removeAll();
                likedList.add(tracks("Liked tracks", favorites()));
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

    private Div tracks(String title, List<Song> items) {
        var rows = box("tracks", new H2(title));
        for (int i = 0; i < items.size(); i++) rows.add(row(items, i));
        if (items.isEmpty()) rows.add(new Paragraph("No tracks here yet."));
        return rows;
    }

    private Div row(List<Song> items, int index) {
        var song = items.get(index);
        var a = song.release();
        return box("track", icon("Play " + song.title(), PLAY, () -> player.play(items, index)),
                cover(a), box("names", new Span(song.title()), new Anchor("library?view=artist&q=" + a.artistId(), a.artist())),
                new Anchor("library?view=album&q=" + a.id(), a.name()),
                like(song), icon("Add " + song.title() + " to playlist", PLUS, () -> choosePlaylist(song)));
    }

    private List<PlaylistRecord> playlists() {
        return playlists.playlists(listener);
    }

    private void refreshPlaylists() {
        playlistLinks.removeAll();
        playlists().forEach(p -> playlistLinks.add(link("library?view=playlist&q=" + p.getId(), p.getName(), LIST)));
    }

    private void newPlaylist(Song initial) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("New playlist");
        TextField name = new TextField("Playlist name");
        name.setMaxLength(60);
        name.setAutofocus(true);
        dialog.add(name);
        var create = new Button("Create", e -> {
            if (name.getValue().isBlank()) {
                name.setInvalid(true);
                return;
            }
            int playlist = playlists.create(listener, name.getValue().strip(), initial == null ? null : initial.id());
            dialog.close();
            go("playlist", playlist);
        });
        create.addClickShortcut(Key.ENTER);
        dialog.getFooter().add(create);
        dialog.open();
    }

    private void choosePlaylist(Song song) {
        var lists = playlists();
        if (lists.isEmpty()) {
            newPlaylist(song);
            return;
        }
        var dialog = new Dialog();
        dialog.setHeaderTitle("Add " + song.title() + " to…");
        var options = box("choices");
        for (var p : lists) {
            options.add(action(p.getName(), LIST, () -> {
                playlists.append(listener, p.getId(), song.id());
                dialog.close();
                go("playlist", p.getId());
            }));
        }
        options.add(action("New playlist", PLUS, () -> {
            dialog.close();
            newPlaylist(song);
        }));
        dialog.add(options);
        dialog.open();
    }

    private Component playlist(String key) {
        var owned = playlists().stream().filter(p -> p.getId().toString().equals(key)).findFirst();
        if (owned.isEmpty()) return new H2("Playlist unavailable");
        int playlist = owned.get().getId();
        var panel = box("tracks");
        fillPlaylist(panel, playlist, owned.get().getName());
        return panel;
    }

    private void fillPlaylist(Div panel, int playlist, String name) {
        panel.removeAll();
        var rows = playlists.entries(listener, playlist);
        var items = rows.stream().map(entry -> songs.get(entry.getTrackId())).toList();
        panel.add(new H1(name));
        if (rows.isEmpty()) {
            panel.add(new Paragraph("Use + beside a track to add it here."), new Anchor("library", "Browse library"));
            return;
        }
        panel.add(action("Play playlist", PLAY, () -> player.play(items, 0)));
        Runnable refresh = () -> fillPlaylist(panel, playlist, name);
        for (int i = 0; i < rows.size(); i++) {
            int target = i;
            var entry = rows.get(i);
            var row = row(items, i);
            var up = icon("Move up", ARROW_UP, () -> move(playlist, entry.getId(), rows.get(target - 1).getId(), refresh));
            up.setEnabled(i > 0);
            var down = icon("Move down", ARROW_DOWN, () -> move(playlist, entry.getId(), rows.get(target + 1).getId(), refresh));
            down.setEnabled(i < rows.size() - 1);
            row.add(up, down, icon("Remove from playlist", X, () -> {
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

    private void move(int playlistId, int entryId, int targetId, Runnable refresh) {
        playlists.move(listener, playlistId, entryId, targetId);
        refresh.run();
    }

    private void upload() {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Upload to the shared catalog");
        var title = new TextField("Track title");
        title.setMaxLength(100);
        var album = new ComboBox<Release>("Release");
        album.setItems(releases.values());
        album.setItemLabelGenerator(a -> a.artist() + " · " + a.name());
        album.setValue(releases.values().iterator().next());
        var upload = new Upload(new AudioFiles().createUploadHandler(key -> {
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
        upload.setEnabled(false);
        Runnable validate = () -> upload.setEnabled(!title.getValue().isBlank() && album.getValue() != null);
        title.setValueChangeMode(com.vaadin.flow.data.value.ValueChangeMode.EAGER);
        title.addValueChangeListener(e -> validate.run());
        album.addValueChangeListener(e -> validate.run());
        upload.addFileRejectedListener(e -> Notification.show(e.getErrorMessage()));
        dialog.add(box("choices", title, album, new Span("WAV or MP3 · 20 MB maximum"), upload));
        dialog.open();
    }
}
