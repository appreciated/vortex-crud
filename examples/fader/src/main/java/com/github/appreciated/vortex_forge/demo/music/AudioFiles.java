package com.github.appreciated.vortex_forge.demo.music;

import com.github.appreciated.vortex_forge.core.file_provider.LocalFileResourceProvider;
import com.vaadin.flow.server.streams.UploadHandler;

import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.function.Consumer;

/** Store audio under generated names. Client filenames never become filesystem paths. */
final class AudioFiles extends LocalFileResourceProvider {
    static final int MAX_BYTES = 20 * 1024 * 1024;

    private final String rejection;

    /** @param rejection told to users who upload something else than a WAV or MP3 */
    AudioFiles(String rejection) {
        super("uploads/audio");
        this.rejection = rejection;
    }

    @Override
    public UploadHandler createUploadHandler(Consumer<String> onStoredKey) {
        return event -> {
            byte[] bytes;
            try (var input = event.getInputStream()) {
                bytes = input.readNBytes(MAX_BYTES + 1);
            }
            String extension = format(bytes);
            if (extension == null) {
                event.reject(rejection);
                return;
            }
            String key = UUID.randomUUID() + extension;
            Files.write(getPathForFile(key), bytes, StandardOpenOption.CREATE_NEW);
            event.getUI().access(() -> onStoredKey.accept(key));
        };
    }

    static String format(byte[] data) {
        if (data.length < 12 || data.length > MAX_BYTES) return null;
        String header = new String(data, 0, 12, java.nio.charset.StandardCharsets.ISO_8859_1);
        if (header.startsWith("RIFF") && header.endsWith("WAVE")) return ".wav";
        if (header.startsWith("ID3") || data[0] == -1 && (data[1] & 0xe0) == 0xe0) return ".mp3";
        return null;
    }
}
