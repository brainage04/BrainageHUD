package io.github.brainage04.brainagehud.util;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class JsonFiles {
    private JsonFiles() {}

    /** Never truncate the player's last file before the new JSON is complete. */
    public static void write(final Path file, final Gson gson, final Object data)
            throws IOException {
        Files.createDirectories(file.getParent());
        final Path temp =
                Files.createTempFile(file.getParent(), file.getFileName().toString(), ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temp)) {
                gson.toJson(data, writer);
            }
            try {
                Files.move(
                        temp,
                        file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** Keep earlier recovery copies, and refuse to replace a file we cannot back up. */
    public static Path preserve(final Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new IOException("Not a regular config file: " + file);
        }
        final String name = file.getFileName() + ".unreadable";
        Path backup = file.resolveSibling(name);
        for (int index = 1; ; index++) {
            try {
                return Files.copy(file, backup);
            } catch (FileAlreadyExistsException exists) {
                backup = file.resolveSibling(name + "." + index);
            }
        }
    }
}
