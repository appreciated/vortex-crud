package com.github.appreciated.vortex_crud.core.file_provider;

import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.UploadHandler;
import jakarta.annotation.Nullable;

import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Storage abstraction for file/media fields ({@code FileField}, {@code ImageField},
 * {@code PdfField}, {@code VideoField}).
 * <p>
 * Local filesystem implementations only need to implement {@link #getResource(String)} and
 * {@link #getPathForFile(String)}. Remote/cloud object storage implementations (e.g., S3 / MinIO)
 * can override {@link #createUploadHandler(Consumer)} and {@link #getResource(String)} without
 * requiring a local filesystem path.
 */
public interface VortexCrudResourceProvider {

    DownloadHandler getResource(String src);

    @Nullable
    default Path getPathForFile(String fileName) {
        return null;
    }

    /**
     * Creates a Vaadin {@link UploadHandler} that persists the uploaded content and invokes
     * {@code onStoredKey} with the stored key/path to bind back onto the entity field.
     */
    default UploadHandler createUploadHandler(Consumer<String> onStoredKey) {
        return UploadHandler.toFile(
                (metadata, file) -> onStoredKey.accept(file.getPath()),
                metadata -> {
                    Path path = getPathForFile(metadata.fileName());
                    if (path == null) {
                        throw new UnsupportedOperationException(
                                getClass().getSimpleName() + " must override createUploadHandler(...) or getPathForFile(...)");
                    }
                    return path.toFile();
                }
        );
    }
}
