package com.github.appreciated.vortex_crud.demo.music;

import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.jooq.service.JooqDataStore;
import com.github.appreciated.vortex_crud.jooq.service.syntactic_sugar.JooqDataStoreConfig;
import org.jooq.DSLContext;
import org.jooq.TableField;
import org.jooq.TableRecord;
import org.jooq.UpdatableRecord;
import org.jooq.impl.TableImpl;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;

import java.util.Map;

import static com.github.appreciated.vortex_crud.demo.music.jooq.Tables.*;

/** Shared metadata only. Listener and playback state belong to the UI. */
@Configuration(proxyBeanMethods = false)
class MusicCatalog {
    final DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>> artists, albums, tracks,
            playlists, entries, favorites, listens;

    MusicCatalog(DSLContext dsl) {
        artists = config(ARTIST, dsl);
        albums = config(ALBUM, dsl);
        tracks = config(TRACK, dsl);
        playlists = config(PLAYLIST, dsl);
        entries = config(PLAYLIST_ENTRY, dsl);
        favorites = config(FAVORITE, dsl);
        listens = config(LISTEN, dsl);
    }

    @Bean
    PlaylistService playlistService(VortexCrudTransactions transactions) {
        return new PlaylistService(this, transactions);
    }

    @SuppressWarnings("unchecked")
    private static <R extends UpdatableRecord<R>> DataStoreConfig<TableRecord<?>, TableField<?, ?>, TableImpl<?>>
    config(TableImpl<R> table, DSLContext dsl) {
        return JooqDataStoreConfig.of(table)
                .dataStoreInstance(new JooqDataStore<>((Class<R>) table.getRecordType(), dsl))
                .fields(Map.of()).build();
    }
}
