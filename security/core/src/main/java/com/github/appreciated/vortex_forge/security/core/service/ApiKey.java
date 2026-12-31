package com.github.appreciated.vortex_forge.security.core.service;

import com.github.appreciated.vortex_forge.core.config.model.ApiKeys;
import com.github.appreciated.vortex_forge.core.entity.reflection.ReflectionService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

public final class ApiKey {

    private static final SecureRandom RANDOM = new SecureRandom();

    private ApiKey() {
    }

    public static String generate() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Stores the hash of a new key and returns the key, which can't be read again. */
    public static <ModelClass, FieldType> String create(ApiKeys<ModelClass, FieldType, ?> apiKeys, ReflectionService<FieldType> reflectionService,
                                                        Object userId, String title) {
        String key = generate();
        var dataStore = apiKeys.dataStoreConfig().dataStoreInstance();
        ModelClass record = dataStore.newInstance();
        reflectionService.setValue(record, apiKeys.userField(), userId);
        reflectionService.setValue(record, apiKeys.titleField(), title);
        reflectionService.setValue(record, apiKeys.hashField(), hash(key));
        reflectionService.setValue(record, apiKeys.createdField(), LocalDateTime.now());
        dataStore.insertRecord(record);
        return key;
    }

    /** A fast hash is enough, because unlike passwords the keys are long and random. */
    public static String hash(String key) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
