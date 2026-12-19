package dev.sdlbackport.bootstrap;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Logger;

/** Early service code. No Minecraft or LWJGL references, including static initializers. */
public final class NativeBootstrap {
    private static final String LIBRARY = "org.lwjgl.glfw.libname";
    private static final int BUFFER_SIZE = 32768;
    private NativeBootstrap() {}

    public static void prepare(boolean client) {
        prepare(client, Paths.get("config"));
    }

    public static Path gameConfig(String[] args) {
        for (int i = 0; i < args.length; i++) {
            if (args[i].startsWith("--gameDir=")) return Paths.get(args[i].substring(10)).resolve("config");
            if ("--gameDir".equals(args[i]) && i + 1 < args.length) return Paths.get(args[i + 1]).resolve("config");
        }
        return Paths.get("config");
    }

    public static void prepare(boolean client, Path configDirectory) {
        if (!client || Boolean.getBoolean("sdlbackport.disabled") || System.getProperty(LIBRARY) != null)
            return;

        String platform = platform(System.getProperty("os.name"), System.getProperty("os.arch"));
        String filename = platform.startsWith("windows-") ? "glfw_sdl.dll"
                : platform.startsWith("macos-") ? "libglfw_sdl.dylib" : "libglfw_sdl.so";
        String resource = "/natives/" + platform + "/" + filename;
        try (InputStream input = NativeBootstrap.class.getResourceAsStream(resource)) {
            if (input == null) throw new IOException("Missing bundled library " + resource);
            Path nativeFile = extract(input, filename);
            if (platform.startsWith("linux-")) stageLinuxHints(configDirectory, nativeFile);
            // Two loader layers may each have their own copy of this class. Publish only once.
            if (System.getProperties().putIfAbsent(LIBRARY, nativeFile.toString()) == null)
                Logger.getLogger("Ember SDL").info("Selected bundled SDL backend: " + platform);
        } catch (IOException e) {
            throw new IllegalStateException("Ember SDL cannot prepare its native backend. "
                    + "Install a complete release JAR or remove it from mods. "
                    + "To temporarily use GLFW, set -Dsdlbackport.disabled=true. " + e.getMessage(), e);
        }
    }

    // No dependency on the game module: this runs before its classes become visible.
    static void stageLinuxHints(Path directory, Path library) throws IOException {
        Path settings = directory.resolve("ember-sdl.properties");
        if (!Files.isRegularFile(settings)) return;
        Properties values = new Properties();
        try (InputStream in = Files.newInputStream(settings)) {
            values.load(in);
        } catch (IOException | IllegalArgumentException e) {
            Logger.getLogger("Ember SDL").warning("Could not read startup hints; using SDL defaults");
            return;
        }
        boolean wayland = !"false".equalsIgnoreCase(values.getProperty("waylandDoubleBuffer", "true").trim());
        boolean x11 = !"false".equalsIgnoreCase(values.getProperty("x11BypassCompositor", "true").trim());
        if (wayland && x11) return;
        Path hints = library.resolveSibling("ember-sdl.hints");
        Files.write(hints, new byte[]{'E', '1', (byte)(wayland ? 1 : 0), (byte)(x11 ? 1 : 0)},
                StandardOpenOption.CREATE_NEW);
        hints.toFile().deleteOnExit();
    }

    public static boolean isClient(String[] args) {
        for (int i = 0; i < args.length; i++) {
            String target = args[i].startsWith("--launchTarget=") ? args[i].substring(15)
                    : args[i].equals("--launchTarget") && i + 1 < args.length ? args[i + 1] : "";
            if (isForgeClient(target)) return true;
        }
        return false;
    }

    public static boolean isForgeClient(String target) {
        return "forgeclient".equals(target) || "forgeclientuserdev".equals(target)
                || "forgeclientdev".equals(target) || "fmlclient".equals(target)
                || "fmlclientuserdev".equals(target) || "fmlclientdev".equals(target);
    }

    public static String platform(String os, String arch) {
        os = os.toLowerCase(Locale.ROOT);
        arch = arch.toLowerCase(Locale.ROOT);
        String cpu;
        switch (arch) {
            case "amd64": case "x86_64": cpu = "x86_64"; break;
            case "aarch64": case "arm64": cpu = "arm64"; break;
            default: throw new IllegalStateException("Ember SDL does not bundle CPU architecture: " + arch);
        }
        String system = os.startsWith("windows") ? "windows"
                : os.startsWith("mac") || os.startsWith("darwin") ? "macos"
                : os.startsWith("linux") ? "linux" : null;
        if (system == null) throw new IllegalStateException("Ember SDL does not support OS: " + os);
        return system + "-" + cpu;
    }

    public static Path extract(byte[] bytes, String filename) throws IOException {
        return extract(new ByteArrayInputStream(bytes), filename);
    }

    /** Caller owns the stream. Copy and verify using one bounded buffer even for large native libraries. */
    public static Path extract(InputStream input, String filename) throws IOException {
        Path name = Paths.get(filename);
        if (filename.isEmpty() || name.isAbsolute() || name.getNameCount() != 1 ||
                !name.getFileName().toString().equals(filename) || filename.indexOf('\\') >= 0 ||
                ".".equals(filename) || "..".equals(filename))
            throw new IOException("Expected a plain filename");
        Path dir = Files.createTempDirectory("sdlbackport-");
        dir.toFile().deleteOnExit();
        Path file = dir.resolve(filename);
        boolean complete = false;
        try {
            MessageDigest digest = sha256();
            byte[] buffer = new byte[BUFFER_SIZE];
            long length = 0;
            try (OutputStream out = Files.newOutputStream(file, StandardOpenOption.CREATE_NEW)) {
                int count;
                while ((count = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, count);
                    out.write(buffer, 0, count);
                    length += count;
                }
            }
            if (length == 0) throw new IOException("Empty resource: " + filename);
            byte[] expected = digest.digest();
            try (InputStream disk = Files.newInputStream(file)) {
                int count;
                while ((count = disk.read(buffer)) != -1) digest.update(buffer, 0, count);
            }
            if (!MessageDigest.isEqual(expected, digest.digest()))
                throw new IOException("Extracted resource checksum mismatch");
            file.toFile().deleteOnExit();
            complete = true;
            return file.toAbsolutePath();
        } finally {
            if (!complete) {
                Files.deleteIfExists(file);
                Files.deleteIfExists(dir);
            }
        }
    }

    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
}
