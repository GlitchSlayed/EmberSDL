package dev.sdlbackport.bootstrap;


import java.io.IOException;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/** SERVICE-layer entry point: deliberately never references LWJGL classes. */
public final class NativeBootstrap {
    private NativeBootstrap() {}

    public static void prepare(boolean client) {
        if (!client || Boolean.getBoolean("sdlbackport.disabled")) return;
        // An explicit launcher override is intentional; never overwrite it.
        if (System.getProperty("org.lwjgl.glfw.libname") != null) return;
        String platform = platform(System.getProperty("os.name"), System.getProperty("os.arch"));
        String filename = platform.startsWith("windows-") ? "glfw_sdl.dll"
                : platform.startsWith("macos-") ? "libglfw_sdl.dylib" : "libglfw_sdl.so";
        String resource = "/natives/" + platform + "/" + filename;
        try (var input = NativeBootstrap.class.getResourceAsStream(resource)) {
            if (input == null) throw new IOException("Missing bundled library " + resource);
            byte[] bytes = input.readAllBytes();
            Path nativeFile = extract(bytes, filename);
            System.setProperty("org.lwjgl.glfw.libname", nativeFile.toString());
            System.getLogger("Ember SDL").log(System.Logger.Level.INFO, "Selected bundled SDL backend: " + platform);
        } catch (IOException e) {
            throw new IllegalStateException("SDL Backport cannot prepare its native backend. "
                    + "Install a complete release JAR or remove it from mods. "
                    + "To temporarily use GLFW, set -Dsdlbackport.disabled=true. " + e.getMessage(), e);
        }
    }

    public static boolean isClient(String[] args) {
        for (int i=0; i<args.length; i++) {
            String target = args[i].startsWith("--launchTarget=") ? args[i].substring(15)
                    : args[i].equals("--launchTarget") && i+1<args.length ? args[i+1] : "";
            if (target.equals("forgeclient") || target.equals("forgeclientuserdev") || target.equals("forgeclientdev")) return true;
        }
        return false; // Dedicated servers/data generators must never initialize graphics.
    }

    public static String platform(String os, String arch) {
        os=os.toLowerCase(Locale.ROOT); arch=arch.toLowerCase(Locale.ROOT);
        String cpu=switch(arch){case "amd64","x86_64" -> "x86_64"; case "aarch64","arm64" -> "arm64";
            default -> throw new IllegalStateException("SDL Backport does not bundle CPU architecture: " + arch);};
        String system=os.startsWith("windows")?"windows":os.startsWith("mac")||os.startsWith("darwin")?"macos":os.startsWith("linux")?"linux":os.startsWith("freebsd")?"freebsd":os.startsWith("openbsd")?"openbsd":os.startsWith("netbsd")?"netbsd":null;
        if(system==null) throw new IllegalStateException("SDL Backport does not support OS: " + os);
        if (system.endsWith("bsd") && !cpu.equals("x86_64"))
            throw new IllegalStateException("Ember SDL currently packages BSD natives only for x86_64: " + system + "-" + cpu);
        return system+"-"+cpu;
    }

    public static Path extract(byte[] bytes, String filename) throws IOException {
        // Private, unique directory avoids cross-process races and stale locked Windows DLLs.
        Path dir=Files.createTempDirectory("sdlbackport-");
        dir.toFile().deleteOnExit();
        Path file=dir.resolve(filename);
        try {
            Files.write(file, bytes, StandardOpenOption.CREATE_NEW);
            file.toFile().deleteOnExit();
            // Check the extracted bytes before giving the absolute path to LWJGL.
            if (!MessageDigest.isEqual(digest(bytes), digest(Files.readAllBytes(file))))
                throw new IOException("Extracted library checksum mismatch");
            return file.toAbsolutePath();
        } catch(IOException e) { Files.deleteIfExists(file); Files.deleteIfExists(dir); throw e; }
    }
    private static byte[] digest(byte[] bytes) {
        try { return MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch(NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
}
