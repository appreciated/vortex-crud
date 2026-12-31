package com.github.appreciated.vortex_crud.core.file_provider;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.testsupport.MapReflectionService;
import com.vaadin.flow.server.streams.DownloadResponse;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DataStoreResourceProviderTest {

    @Test
    @SuppressWarnings("unchecked")
    void storesAndLoadsBlobThroughDataStore() throws Exception {
        Map<Object, Map<String, Object>> table = new HashMap<>();
        VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
        when(store.newInstance()).thenAnswer(inv -> new HashMap<String, Object>());
        when(store.insertRecord(any())).thenAnswer(inv -> {
            Map<String, Object> rec = inv.getArgument(0);
            int id = table.size() + 1;
            rec.put("id", id);
            table.put(id, rec);
            return id;
        });
        when(store.parseId(anyString())).thenAnswer(inv -> Integer.valueOf(inv.getArgument(0)));
        when(store.getRecordById(any())).thenAnswer(inv -> table.get(inv.getArgument(0)));

        var provider = DataStoreResourceProvider.<Map<String, Object>, String>builder()
                .dataStore(store)
                .reflectionService(new MapReflectionService())
                .dataField("data")
                .contentTypeField("mime")
                .fileNameField("filename")
                .maxBytes(1024L)
                .build();

        byte[] png = "fake-png-bytes".getBytes(StandardCharsets.UTF_8);
        String key = provider.storeBytes(png, "avatar.png", "image/png");
        assertEquals("1", key);
        assertEquals("image/png", table.get(1).get("mime"));
        assertEquals("avatar.png", table.get(1).get("filename"));

        DownloadResponse resp = provider.loadResponse("1");
        assertEquals("image/png", resp.getContentType());
        assertEquals("avatar.png", resp.getFileName());
        assertEquals(png.length, resp.getContentLength());
        assertArrayEquals(png, resp.getInputStream().readAllBytes());

        // Upload handler creation works and size limit is enforced
        assertNotNull(provider.createUploadHandler(k -> {}));
        assertNotNull(provider.getResource("1"));
        assertThrows(IllegalArgumentException.class, () -> provider.storeBytes(new byte[2048], "big.bin", "application/octet-stream"));
        assertThrows(IllegalArgumentException.class, () -> provider.storeBytes(null, "null.bin", null));
    }

    @Test
    @SuppressWarnings("unchecked")
    void returns404WhenMissingOrInvalidAndSupportsDirectFromBytes() {
        VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
        when(store.parseId("bad")).thenThrow(new IllegalArgumentException("not an id"));
        when(store.parseId("99")).thenReturn(99);
        when(store.getRecordById(99)).thenReturn(null);
        when(store.parseId("2")).thenReturn(2);
        when(store.getRecordById(2)).thenReturn(Map.of("id", 2));

        var provider = DataStoreResourceProvider.<Map<String, Object>, String>builder()
                .dataStore(store)
                .reflectionService(new MapReflectionService())
                .dataField("data")
                .build();

        assertEquals(404, provider.loadResponse(null).getError());
        assertEquals(404, provider.loadResponse("  ").getError());
        assertEquals(404, provider.loadResponse("bad").getError());
        assertEquals(404, provider.loadResponse("99").getError());
        assertEquals(404, provider.loadResponse("2").getError());

        assertNotNull(DataStoreResourceProvider.fromBytes(new byte[]{1, 2, 3}, "a.png", "image/png"));
    }
}
