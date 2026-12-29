package com.github.appreciated.vortex_crud.demo.music;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudTransactions;
import com.github.appreciated.vortex_crud.core.ui.factories.route.kanban.component.FractionalIndex;
import com.github.appreciated.vortex_crud.demo.music.jooq.tables.records.PlaylistEntryRecord;
import com.github.appreciated.vortex_crud.demo.music.jooq.tables.records.PlaylistRecord;

import java.util.ArrayList;
import java.util.List;

import static com.github.appreciated.vortex_crud.demo.music.jooq.Tables.PLAYLIST;
import static com.github.appreciated.vortex_crud.demo.music.jooq.Tables.PLAYLIST_ENTRY;

final class PlaylistService {
    private static final int POSITION_GAP = 1024;
    private final MusicCatalog catalog;
    private final VortexCrudTransactions transactions;

    PlaylistService(MusicCatalog catalog, VortexCrudTransactions transactions) {
        this.catalog = catalog;
        this.transactions = transactions;
    }

    List<PlaylistRecord> playlists(String listener) {
        return catalog.playlists.dataStoreInstance().getRecordsFromTableWhereColumnEquals(
                PLAYLIST.LISTENER, listener, 0, Integer.MAX_VALUE).stream().map(PlaylistRecord.class::cast).toList();
    }

    int create(String listener, String name, Integer firstTrack) {
        return transactions.execute(() -> {
            var store = catalog.playlists.dataStoreInstance();
            var playlist = (PlaylistRecord) store.newInstance();
            playlist.setListener(listener);
            playlist.setName(name);
            store.insertRecord(playlist);
            if (firstTrack != null) {
                addEntry(playlist.getId(), firstTrack);
            }
            return playlist.getId();
        });
    }

    void rename(String listener, int playlistId, String name) {
        transactions.executeWithoutResult(() -> {
            if (owns(listener, playlistId)) {
                var store = catalog.playlists.dataStoreInstance();
                var playlist = (PlaylistRecord) store.getRecordById(playlistId);
                playlist.setName(name);
                store.updateRecordById(playlist);
            }
        });
    }

    void delete(String listener, int playlistId) {
        transactions.executeWithoutResult(() -> {
            if (owns(listener, playlistId)) {
                catalog.playlists.dataStoreInstance().deleteRecordById(playlistId);
            }
        });
    }

    List<PlaylistEntryRecord> entries(String listener, int playlistId) {
        return owns(listener, playlistId) ? loadEntries(playlistId) : List.of();
    }

    void append(String listener, int playlistId, int trackId) {
        transactions.executeWithoutResult(() -> {
            if (owns(listener, playlistId)) {
                addEntry(playlistId, trackId);
            }
        });
    }

    void remove(String listener, int playlistId, int entryId) {
        transactions.executeWithoutResult(() -> {
            if (owns(listener, playlistId)) {
                var store = catalog.entries.dataStoreInstance();
                var entry = (PlaylistEntryRecord) store.getRecordById(entryId);
                if (entry != null && entry.getPlaylistId() == playlistId) {
                    store.deleteRecordById(entryId);
                }
            }
        });
    }

    void move(String listener, int playlistId, int entryId, int targetId) {
        transactions.executeWithoutResult(() -> {
            var rows = new ArrayList<>(entries(listener, playlistId));
            int from = indexOf(rows, entryId);
            int to = indexOf(rows, targetId);
            if (from < 0 || to < 0 || from == to) {
                return;
            }
            var moved = rows.remove(from);
            rows.add(to, moved);
            Integer prev = to == 0 ? null : rows.get(to - 1).getPosition();
            Integer next = to == rows.size() - 1 ? null : rows.get(to + 1).getPosition();
            int rank = FractionalIndex.generateKeyBetween(prev, next);
            if (prev != null && rank <= prev || next != null && rank >= next) {
                for (int i = 0; i < rows.size(); i++) {
                    setPosition(rows.get(i), Math.multiplyExact(i, POSITION_GAP));
                }
            } else {
                setPosition(moved, rank);
            }
        });
    }

    private boolean owns(String listener, int playlistId) {
        var playlist = (PlaylistRecord) catalog.playlists.dataStoreInstance().getRecordById(playlistId);
        return playlist != null && listener.equals(playlist.getListener());
    }

    private List<PlaylistEntryRecord> loadEntries(int playlistId) {
        return catalog.entries.dataStoreInstance().getRecordsFromTableWhereColumnEqualsOrdered(
                PLAYLIST_ENTRY.PLAYLIST_ID, playlistId, PLAYLIST_ENTRY.POSITION, 0, Integer.MAX_VALUE)
                .stream().map(PlaylistEntryRecord.class::cast).toList();
    }

    private void addEntry(int playlistId, int trackId) {
        var rows = loadEntries(playlistId);
        var store = catalog.entries.dataStoreInstance();
        var entry = (PlaylistEntryRecord) store.newInstance();
        entry.setPlaylistId(playlistId);
        entry.setTrackId(trackId);
        entry.setPosition(rows.isEmpty() ? 0 : Math.addExact(rows.getLast().getPosition(), POSITION_GAP));
        store.insertRecord(entry);
    }

    private void setPosition(PlaylistEntryRecord entry, int rank) {
        entry.setPosition(rank);
        catalog.entries.dataStoreInstance().updateRecordById(entry);
    }

    private static int indexOf(List<PlaylistEntryRecord> rows, int id) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).getId() == id) return i;
        }
        return -1;
    }
}
