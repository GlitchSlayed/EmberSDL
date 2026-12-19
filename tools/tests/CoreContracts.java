package dev.sdlbackport;

import dev.sdlbackport.bootstrap.NativeBootstrap;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Stream;

/** No loader, GLFW or Minecraft API doubles are used by this test. */
public final class CoreContracts {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    private static long count(Path path) throws IOException {
        try (Stream<Path> files = Files.list(path)) { return files.count(); }
    }
    public static final class Manager {
        long value;
        public void setup(long window) { value = window; }
    }

    public static void main(String[] args) throws Exception {
        Path temp = Paths.get(System.getProperty("java.io.tmpdir"));
        check(NativeBootstrap.isClient(new String[] {"--launchTarget=fmlclient"}));
        check(NativeBootstrap.isClient(new String[] {"--launchTarget", "forgeclientuserdev"}));
        check(!NativeBootstrap.isClient(new String[] {"--launchTarget=forgeserver"}));
        check(!NativeBootstrap.isClient(new String[] {"--launchTarget", "forgeclientdata"}));
        check(!NativeBootstrap.isClient(new String[] {"--launchTarget"}));
        check(NativeBootstrap.gameConfig(new String[] {"--gameDir=a b"}).equals(Paths.get("a b", "config")));
        check(NativeBootstrap.gameConfig(new String[] {"--gameDir", "a b"}).equals(Paths.get("a b", "config")));
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        for (String os : new String[]{"Windows 11", "Mac OS X", "Darwin", "LINUX"}) {
            for (String arch : new String[]{"amd64", "x86_64", "arm64", "aarch64"}) {
                String suffix = arch.startsWith("a") && !arch.equals("amd64") ? "arm64" : "x86_64";
                check(NativeBootstrap.platform(os, arch).endsWith("-" + suffix));
            }
        }
        for (String os : new String[]{"FreeBSD", "OpenBSD", "NetBSD", "SunOS"}) {
            try { NativeBootstrap.platform(os, "amd64"); throw new AssertionError(); }
            catch (IllegalStateException expected) {}
        }
        byte[] data = new byte[1234567];
        for (int i = 0; i < data.length; i++) data[i] = (byte)(i * 13);
        Path first = NativeBootstrap.extract(data, "one.bin");
        Path second = NativeBootstrap.extract(new ByteArrayInputStream(data), "one.bin");
        check(first.isAbsolute() && !first.equals(second));
        check(Arrays.equals(data, Files.readAllBytes(first)) && Arrays.equals(data, Files.readAllBytes(second)));
        long before = count(temp);
        for (String name : new String[]{"", "..", ".", "../bad", "a/b", "/tmp/bad", "a\\b"}) {
            try { NativeBootstrap.extract(data, name); throw new AssertionError(); }
            catch (IOException expected) {}
        }
        try { NativeBootstrap.extract(new byte[0], "empty"); throw new AssertionError(); }
        catch (IOException expected) {}
        try {
            NativeBootstrap.extract(new InputStream() {
                public int read() throws IOException { throw new IOException("fixture"); }
            }, "failed");
            throw new AssertionError();
        } catch (IOException expected) {}
        check(count(temp) == before);

        Path dir = temp.resolve("settings");
        EmberConfig c = EmberConfig.read(dir);
        check(!c.flag("batchedInput") && c.defaultOn("waylandDoubleBuffer") && c.waitMs() == 50);
        EmberConfig.createDefaults(dir);
        Path file = dir.resolve(EmberConfig.FILE);
        Files.write(file, ("futureKey=kept\nfullscreenDisplay=999\nswapMode=IMMEDIATE\n"
                + "waylandDoubleBuffer=false\nx11BypassCompositor=true\nqueueWaitMs=-4\n").getBytes(StandardCharsets.US_ASCII));
        EmberConfig.createDefaults(dir);
        c = EmberConfig.read(dir);
        check(c.swapMode() == 2 && c.display() == 3 && c.waitMs() == 1);
        check(!c.defaultOn("waylandDoubleBuffer") && c.defaultOn("x11BypassCompositor"));
        c.set(true, true, true, 2);
        c.setPresentation(1, 150, true, false, true);
        c.write(dir);
        c = EmberConfig.read(dir);
        check(c.flag("batchedInput") && c.flag("gpuQueueLimit") && c.flag("adaptiveVsync"));
        check(c.swapMode() == 1 && c.waitMs() == 50 && c.flag("presentationStats"));
        check(new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1).contains("futureKey=kept"));
        check(count(dir) == 1);

        String key = "org.lwjgl.glfw.libname";
        System.clearProperty(key);
        NativeBootstrap.prepare(false, dir);
        check(System.getProperty(key) == null);
        System.setProperty("sdlbackport.disabled", "true");
        NativeBootstrap.prepare(true, dir);
        check(System.getProperty(key) == null);
        System.clearProperty("sdlbackport.disabled");
        System.setProperty(key, "launcher");
        NativeBootstrap.prepare(true, dir);
        check("launcher".equals(System.getProperty(key)));
        System.clearProperty(key);
        NativeBootstrap.prepare(true, dir);
        Path selected = Paths.get(System.getProperty(key));
        check(Arrays.equals(Files.readAllBytes(selected), "fixture".getBytes(StandardCharsets.US_ASCII)));
        if (selected.toString().endsWith(".so")) {
            check(Arrays.equals(Files.readAllBytes(selected.resolveSibling("ember-sdl.hints")), new byte[]{'E','1',0,1}));
        }
        NativeBootstrap.prepare(true, dir);
        check(System.getProperty(key).equals(selected.toString()));
        Files.write(file, ("batchedInput=true\nbroken=" + "\\" + "uZZZZ").getBytes(StandardCharsets.US_ASCII));
        try { EmberConfig.read(dir); throw new AssertionError(); } catch (IOException expected) {}

        Manager manager = new Manager();
        InputCompatibility.setupIxerisInput(manager, 42, false);
        InputCompatibility.setupIxerisInput(manager, 43, true);
        check(manager.value == 42 && InputCompatibility.batchingAllowed());
        InputCompatibility.detectIxeris(true);
        InputCompatibility.detectIxeris(false);
        check(!InputCompatibility.batchingAllowed());
        System.out.println("PASS real Java core: platform guards, extraction cleanup, config, hint staging and Ixeris");
    }
}
