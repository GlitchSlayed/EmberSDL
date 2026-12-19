package dev.sdlbackport;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.StandardOpenOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/** File format shared by all loaders. Never initializes the GLFW bindings. */
final class EmberConfig {
    static final String FILE = "ember-sdl.properties";
    private final Properties values;

    EmberConfig() {
        values = new Properties();
    }

    static EmberConfig read(Path directory) throws IOException {
        EmberConfig config = new EmberConfig();
        try (InputStream input = Files.newInputStream(directory.resolve(FILE))) {
            config.values.load(input);
        } catch (NoSuchFileException ignored) {
            // Optional file. Keep the same safe defaults on every loader.
        } catch (IllegalArgumentException malformed) {
            // Discard the entire partial read, including any earlier valid keys.
            throw new IOException("Malformed " + FILE, malformed);
        }
        return config;
    }

    boolean flag(String key) {
        return Boolean.parseBoolean(values.getProperty(key, "false").trim());
    }

    boolean defaultOn(String key) {
        return !"false".equalsIgnoreCase(values.getProperty(key, "true").trim());
    }

    int swapMode() {
        String mode = values.getProperty("swapMode", "game").trim();
        if ("sync".equalsIgnoreCase(mode)) return 1;
        if ("immediate".equalsIgnoreCase(mode)) return 2;
        return 0;
    }

    int waitMs() {
        try {
            return clampBudget(Integer.parseInt(values.getProperty("queueWaitMs", "50").trim()));
        } catch (NumberFormatException ignored) {
            return 50;
        }
    }

    private static int clampBudget(int budget) { return Math.max(1, Math.min(50, budget)); }

    void setPresentation(int mode, int budget, boolean timing, boolean wayland, boolean x11) {
        values.setProperty("swapMode", mode == 2 ? "immediate" : mode == 1 ? "sync" : "game");
        values.setProperty("queueWaitMs", Integer.toString(clampBudget(budget)));
        values.setProperty("presentationStats", Boolean.toString(timing));
        values.setProperty("waylandDoubleBuffer", Boolean.toString(wayland));
        values.setProperty("x11BypassCompositor", Boolean.toString(x11));
    }

    int display() {
        try {
            return Math.max(0, Math.min(3, Integer.parseInt(values.getProperty("fullscreenDisplay", "0").trim())));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    void set(boolean batch, boolean queue, boolean adaptive, int display) {
        values.setProperty("batchedInput", Boolean.toString(batch));
        values.setProperty("gpuQueueLimit", Boolean.toString(queue));
        values.setProperty("adaptiveVsync", Boolean.toString(adaptive));
        values.setProperty("fullscreenDisplay", Integer.toString(Math.max(0, Math.min(3, display))));
    }

    static void createDefaults(Path directory) throws IOException {
        if (Files.exists(directory.resolve(FILE))) return;
        Files.createDirectories(directory);
        EmberConfig defaults = new EmberConfig();
        defaults.set(false, false, false, 0);
        defaults.setPresentation(0, 50, false, true, true);
        try (OutputStream out = Files.newOutputStream(directory.resolve(FILE), StandardOpenOption.CREATE_NEW)) {
            defaults.values.store(out, "Ember SDL - swapMode: game, sync, immediate; queueWaitMs: 1..50");
        } catch (FileAlreadyExistsException ignored) {
            // A second game instance created it first. Never replace it.
        }
    }

    void write(Path directory) throws IOException {
        Files.createDirectories(directory);
        Path target = directory.resolve(FILE);
        Path tmp = Files.createTempFile(directory, "ember-sdl-", ".tmp");
        try {
            try (OutputStream out = Files.newOutputStream(tmp)) {
                values.store(out, "Ember SDL - GlitchSlayed");
            }
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
