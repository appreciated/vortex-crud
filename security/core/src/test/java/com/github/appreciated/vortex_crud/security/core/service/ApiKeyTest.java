package com.github.appreciated.vortex_crud.security.core.service;

import com.github.appreciated.vortex_crud.core.config.model.ApiKeys;
import com.github.appreciated.vortex_crud.core.config.model.DataStoreConfig;
import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiKeyTest {

    @Test
    void generateProducesDistinctUrlSafeTokensAndHashIsSha256Hex() {
        String first = ApiKey.generate();
        String second = ApiKey.generate();

        assertEquals(43, first.length());
        assertNotEquals(first, second);
        assertFalse(first.contains("+") || first.contains("/") || first.contains("="));

        String hash = ApiKey.hash("secret-token");
        assertEquals(64, hash.length());
        assertEquals(hash, ApiKey.hash("secret-token"));
        assertNotEquals(hash, ApiKey.hash("other-token"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void createStoresHashedKeyAndReturnsPlaintext() {
        Map<String, Object> record = new HashMap<>();
        VortexCrudDataStore<String, Map<String, Object>> store = mock(VortexCrudDataStore.class);
        when(store.newInstance()).thenReturn(record);

        DataStoreConfig<Map<String, Object>, String, Object> dsConfig = DataStoreConfig.<Map<String, Object>, String, Object>builder()
                .dataStoreInstance(store)
                .fields(Map.of())
                .build();
        ApiKeys<Map<String, Object>, String, Object> apiKeys = new ApiKeys<>(dsConfig, "userId", "hash", "title", "created");

        ReflectionService<String> reflection = new ReflectionService<>() {
            @Override public <T> String getString(T e, String f) { Object v = ((Map<?, ?>) e).get(f); return v != null ? v.toString() : null; }
            @Override public <T> Object getValue(T e, String f) { return ((Map<?, ?>) e).get(f); }
            @Override public <T> void setValue(T e, String f, Object v) { ((Map<String, Object>) e).put(f, v); }
            @Override public <T> Object getId(T e) { return ((Map<?, ?>) e).get("id"); }
            @Override public <T> boolean addAll(T e, String f, Collection<?> c) { return false; }
            @Override public <T> boolean removeAll(T e, String f, Collection<?> c) { return false; }
        };

        String plain = ApiKey.create(apiKeys, reflection, 7, "CI token");

        assertNotNull(plain);
        assertEquals(7, record.get("userId"));
        assertEquals("CI token", record.get("title"));
        assertEquals(ApiKey.hash(plain), record.get("hash"));
        assertInstanceOf(LocalDateTime.class, record.get("created"));
        verify(store).insertRecord(record);
    }
}
