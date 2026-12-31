package com.github.appreciated.vortex_crud.core.file_provider;

import com.github.appreciated.vortex_crud.core.entity.data_store.VortexCrudDataStore;
import com.github.appreciated.vortex_crud.core.entity.reflection.ReflectionService;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import com.vaadin.flow.server.streams.UploadHandler;
import jakarta.annotation.Nullable;
import lombok.Builder;

import java.io.ByteArrayInputStream;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * {@link VortexCrudResourceProvider} that stores and serves binary content ({@code byte[]} BLOB /
 * {@code BYTEA} columns) through a {@link VortexCrudDataStore} instead of the local filesystem.
 * <p>
 * Works both for a dedicated files/blobs table (where {@link #createUploadHandler(Consumer)}
 * inserts a row and returns its ID as the stored key) and for reading a BLOB column from the same
 * table keyed by record ID. For an already-loaded {@code byte[]} column on the current row, use
 * {@link #fromBytes(byte[], String, String)} to stream it without an extra query.
 */
public class DataStoreResourceProvider<ModelClass, FieldType> implements VortexCrudResourceProvider {

    public static final long DEFAULT_MAX_BYTES = 10L * 1024 * 1024;
    private static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

    private final VortexCrudDataStore<FieldType, ModelClass> dataStore;
    private final ReflectionService<FieldType> reflectionService;
    private final FieldType dataField;
    @Nullable
    private final FieldType contentTypeField;
    @Nullable
    private final FieldType fileNameField;
    private final long maxBytes;

    @Builder
    public DataStoreResourceProvider(VortexCrudDataStore<FieldType, ModelClass> dataStore,
                                     ReflectionService<FieldType> reflectionService,
                                     FieldType dataField,
                                     @Nullable FieldType contentTypeField,
                                     @Nullable FieldType fileNameField,
                                     Long maxBytes) {
        this.dataStore = Objects.requireNonNull(dataStore, "dataStore");
        this.reflectionService = Objects.requireNonNull(reflectionService, "reflectionService");
        this.dataField = Objects.requireNonNull(dataField, "dataField");
        this.contentTypeField = contentTypeField;
        this.fileNameField = fileNameField;
        this.maxBytes = maxBytes != null && maxBytes > 0 ? maxBytes : DEFAULT_MAX_BYTES;
    }

    @Override
    public DownloadHandler getResource(String src) {
        return DownloadHandler.fromInputStream(event -> loadResponse(src));
    }

    @Override
    public UploadHandler createUploadHandler(Consumer<String> onStoredKey) {
        return UploadHandler.inMemory((metadata, bytes) -> {
            String key = storeBytes(bytes, metadata.fileName(), metadata.contentType());
            onStoredKey.accept(key);
        });
    }

    String storeBytes(byte[] bytes, @Nullable String fileName, @Nullable String contentType) {
        if (bytes == null) {
            throw new IllegalArgumentException("Uploaded content must not be null");
        }
        if (bytes.length > maxBytes) {
            throw new IllegalArgumentException("File exceeds maximum allowed size of " + maxBytes + " bytes");
        }
        ModelClass record = dataStore.newInstance();
        reflectionService.setValue(record, dataField, bytes);
        if (contentTypeField != null) {
            reflectionService.setValue(record, contentTypeField,
                    contentType != null && !contentType.isBlank() ? contentType : DEFAULT_CONTENT_TYPE);
        }
        if (fileNameField != null && fileName != null) {
            reflectionService.setValue(record, fileNameField, fileName);
        }
        Object id = dataStore.insertRecord(record);
        return String.valueOf(id);
    }

    DownloadResponse loadResponse(String src) {
        if (src == null || src.isBlank()) {
            return DownloadResponse.error(404);
        }
        Object id;
        try {
            id = dataStore.parseId(src);
        } catch (IllegalArgumentException e) {
            return DownloadResponse.error(404);
        }
        ModelClass record = dataStore.getRecordById(id);
        if (record == null) {
            return DownloadResponse.error(404);
        }
        Object raw = reflectionService.getValue(record, dataField);
        if (!(raw instanceof byte[] bytes) || bytes.length == 0) {
            return DownloadResponse.error(404);
        }
        String contentType = contentTypeField != null ? reflectionService.getString(record, contentTypeField) : null;
        if (contentType == null || contentType.isBlank()) {
            contentType = DEFAULT_CONTENT_TYPE;
        }
        String fileName = fileNameField != null ? reflectionService.getString(record, fileNameField) : null;
        if (fileName == null || fileName.isBlank()) {
            fileName = src;
        }
        return new DownloadResponse(new ByteArrayInputStream(bytes), fileName, contentType, bytes.length);
    }

    /**
     * Wraps an already-loaded {@code byte[]} BLOB (e.g. from a column on the current row) in a
     * {@link DownloadHandler} without issuing an additional database query.
     */
    public static DownloadHandler fromBytes(byte[] bytes, String fileName, @Nullable String contentType) {
        String safeName = fileName != null && !fileName.isBlank() ? fileName : "file";
        String safeType = contentType != null && !contentType.isBlank() ? contentType : DEFAULT_CONTENT_TYPE;
        return DownloadHandler.fromInputStream(event -> {
            if (bytes == null || bytes.length == 0) {
                return DownloadResponse.error(404);
            }
            return new DownloadResponse(new ByteArrayInputStream(bytes), safeName, safeType, bytes.length);
        });
    }
}
