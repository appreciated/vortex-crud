package com.github.appreciated.vortex_forge.demo.music;

import com.github.appreciated.vortex_forge.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_forge.core.entity.data_store.VortexTransactions;
import com.github.appreciated.vortex_forge.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_forge.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SortField;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.UpdatableRecord;
import org.jooq.impl.DSL;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.github.appreciated.vortex_forge.demo.music.MusicShell.Release;
import static com.github.appreciated.vortex_forge.demo.music.MusicShell.Song;
import static com.github.appreciated.vortex_forge.demo.music.jooq.Tables.*;

/** Shared metadata and the queries of the catalog. Listener and playback state belong to the UI. */
@Configuration(proxyBeanMethods = false)
class MusicCatalog {
    private static final List<Field<?>> RELEASE = List.of(ALBUM.ID, ALBUM.ARTIST_ID, ALBUM.TITLE, ARTIST.NAME, ALBUM.GENRE, ALBUM.COVER);
    final DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> artists, albums, tracks,
            playlists, entries, favorites, listens;

    private final DSLContext dsl;

    MusicCatalog(DSLContext dsl) {
        this.dsl = dsl;
        artists = config(ARTIST, dsl);
        albums = config(ALBUM, dsl);
        tracks = config(TRACK, dsl);
        playlists = config(PLAYLIST, dsl);
        entries = config(PLAYLIST_ENTRY, dsl);
        favorites = config(FAVORITE, dsl);
        listens = config(LISTEN, dsl);
    }

    @Bean
    PlaylistService playlistService(VortexTransactions transactions) {
        return new PlaylistService(this, transactions);
    }

    List<Song> songs(Condition condition, int offset, int limit) {
        return dsl.select(TRACK.ID, TRACK.TITLE, TRACK.AUDIO_KEY).select(RELEASE)
                .from(TRACK).join(ALBUM).on(ALBUM.ID.eq(TRACK.ALBUM_ID)).join(ARTIST).on(ARTIST.ID.eq(ALBUM.ARTIST_ID))
                .where(condition).orderBy(TRACK.ID).offset(offset).limit(limit)
                .fetch(row -> new Song(row.get(TRACK.ID), row.get(TRACK.TITLE), release(row), row.get(TRACK.AUDIO_KEY)));
    }

    /** In the order of the IDs. */
    List<Song> songs(List<Integer> ids) {
        var byId = songs(TRACK.ID.in(ids), 0, ids.size()).stream().collect(Collectors.toMap(Song::id, song -> song));
        return ids.stream().map(byId::get).toList();
    }

    int countSongs(Condition condition) {
        return dsl.fetchCount(dsl.select(TRACK.ID).from(TRACK).join(ALBUM).on(ALBUM.ID.eq(TRACK.ALBUM_ID)).where(condition));
    }

    List<Release> releases(Condition condition, SortField<?> order, int offset, int limit) {
        return dsl.select(RELEASE).from(ALBUM).join(ARTIST).on(ARTIST.ID.eq(ALBUM.ARTIST_ID))
                .where(condition).orderBy(order).offset(offset).limit(limit).fetch(MusicCatalog::release);
    }

    Map<Integer, String> artistsNamed(String text, int limit) {
        var condition = text.length() >= 3
                ? ARTIST.NAME.containsIgnoreCase(text).or(DSL.condition("{0} <% {1}", DSL.val(text), ARTIST.NAME))
                : ARTIST.NAME.containsIgnoreCase(text);
        return dsl.select(ARTIST.ID, ARTIST.NAME).from(ARTIST).where(condition)
                .orderBy(ARTIST.ID).limit(limit).fetchMap(ARTIST.ID, ARTIST.NAME);
    }

    /** Every song once, the last one played first. */
    List<Song> history(String listener, int offset, int limit) {
        return songs(dsl.select(LISTEN.TRACK_ID).from(LISTEN).where(LISTEN.LISTENER.eq(listener))
                .groupBy(LISTEN.TRACK_ID).orderBy(DSL.max(LISTEN.ID).desc()).offset(offset).limit(limit).fetch(LISTEN.TRACK_ID));
    }

    private static Release release(Record row) {
        return new Release(row.get(ALBUM.ID), row.get(ALBUM.ARTIST_ID), row.get(ALBUM.TITLE), row.get(ARTIST.NAME),
                row.get(ALBUM.GENRE), row.get(ALBUM.COVER));
    }

    @SuppressWarnings("unchecked")
    private static <R extends UpdatableRecord<R>> DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>>
    config(TableImpl<R> table, DSLContext dsl) {
        return JooqDataStoreConfig.of(table)
                .dataStoreInstance(new JooqDataStore<>((Class<R>) table.getRecordType(), dsl))
                .fields(Map.of()).build();
    }
}
