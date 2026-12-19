package dev.sdlbackport;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.JNI;

public final class EmberSettings {
    public static boolean adaptive;
    public static boolean batchedInput;
    public static boolean queueLimit;
    public static int monitor;
    public static int swapMode;
    public static int queueWaitMs = 50;
    public static boolean presentationStats;
    public static boolean waylandDoubleBuffer = true, x11BypassCompositor = true;
    public static final String[] MODES = {"Follow game", "Force sync", "Immediate (may tear)"};
    public static String error = "";
    public static final String[] MONITORS = {
        "Auto (Wayland: current)", "Current display", "Primary display", "Minecraft choice"
    };
    private static Path configDirectory = Paths.get("config");
    private static BooleanSupplier vsync = () -> true;

    private EmberSettings() {}

    public static void initialize(Path directory, BooleanSupplier gameVsync) {
        configDirectory = directory;
        vsync = gameVsync;
        load();
    }

    /** File-only adapters never force the game's current swap interval. */
    public static void initializeFileOnly(Path directory) {
        initialize(directory, null);
        Logger logger = Logger.getLogger("Ember SDL");
        if (!error.isEmpty()) logger.warning(error);
        if (active()) {
            try { EmberConfig.createDefaults(directory); }
            catch (IOException e) { logger.warning("Cannot create default config: " + e.getMessage()); }
            logger.info("SDL backend active; settings: " + directory.resolve(EmberConfig.FILE));
        }
        else logger.warning("SDL inactive. Check launcher overrides or -Dsdlbackport.disabled.");
    }

    public static void load() {
        EmberConfig config;
        error = "";
        try {
            config = EmberConfig.read(configDirectory);
        } catch (IOException e) {
            error = "Could not read settings; using defaults.";
            config = new EmberConfig();
        }
        batchedInput = config.flag("batchedInput");
        queueLimit = config.flag("gpuQueueLimit");
        adaptive = config.flag("adaptiveVsync");
        monitor = config.display();
        swapMode = config.swapMode();
        queueWaitMs = config.waitMs();
        presentationStats = config.flag("presentationStats");
        waylandDoubleBuffer = config.defaultOn("waylandDoubleBuffer");
        x11BypassCompositor = config.defaultOn("x11BypassCompositor");
        apply(false);
    }

    public static boolean active() {
        String version = GLFW.glfwGetVersionString();
        return version != null && version.contains("SDL3 backport");
    }

    private static long extension(String name) {
        return active() ? GLFW.getLibrary().getFunctionAddress(name) : 0;
    }

    public static boolean configurable() { return extension("glfwSDLConfigure") != 0; }
    public static boolean queueConfigurable() { return extension("glfwSDLSetQueueLimit") != 0; }

    public static boolean presentationConfigurable() { return extension("glfwSDLSetPresentation") != 0; }

    public static int presentationValue(int field) {
        long fn = extension("glfwSDLGetPresentation");
        return fn == 0 ? Integer.MIN_VALUE : JNI.invokeI(field, fn);
    }

    private static String intervalName(int value) {
        switch (value) {
            case Integer.MIN_VALUE: return "?";
            case -1: return "adaptive";
            case 0: return "off";
            case 1: return "sync";
            default: return Integer.toString(value);
        }
    }

    public static String presentationStatus() {
        int reason = presentationValue(3);
        if (reason == Integer.MIN_VALUE) return "Swap interval not reported";
        String detail;
        switch (reason) {
            case 1: case 2: detail = " (fallback)"; break;
            case 3: detail = " (rejected)"; break;
            case 4: detail = " (driver override)"; break;
            default: detail = "";
        }
        return "Requested " + intervalName(presentationValue(1)) + " / SDL "
                + intervalName(presentationValue(2)) + detail;
    }

    public static int queueStatus() {
        long address = extension("glfwSDLGetQueueLimitStatus");
        return address == 0 ? -1 : JNI.invokeI(address);
    }

    public static void apply(boolean refreshVsync) {
        long configure = extension("glfwSDLConfigure");
        if (configure == 0) return;
        JNI.invokeV(adaptive ? 1 : 0, monitor, configure);
        long present = GLFW.getLibrary().getFunctionAddress("glfwSDLSetPresentation");
        if (present != 0) {
            JNI.invokeV(0, swapMode, present);
            JNI.invokeV(1, queueWaitMs, present);
            JNI.invokeV(2, presentationStats ? 1 : 0, present);
        }
        long queue = GLFW.getLibrary().getFunctionAddress("glfwSDLSetQueueLimit");
        if (queue != 0) JNI.invokeV(queueLimit ? 1 : 0, queue);
        if (refreshVsync && vsync != null) GLFW.glfwSwapInterval(vsync.getAsBoolean() ? 1 : 0);
    }

    public static boolean save() {
        try {
            // Keep keys from newer ports. Never truncate a malformed or unreadable user file.
            EmberConfig config = EmberConfig.read(configDirectory);
            config.set(batchedInput, queueLimit, adaptive, monitor);
            config.setPresentation(swapMode, queueWaitMs, presentationStats, waylandDoubleBuffer, x11BypassCompositor);
            config.write(configDirectory);
        } catch (IOException e) {
            error = "Could not save. Check config format and permissions.";
            return false;
        }
        error = "";
        apply(true);
        return true;
    }

    public static String driver() {
        long address = GLFW.getLibrary().getFunctionAddress("glfwGetPlatform");
        if (address == 0) return "Unknown";
        switch (JNI.invokeI(address)) {
            case 0x00060003: return "Wayland";
            case 0x00060004: return "X11";
            case 0x00060001: return "Windows";
            case 0x00060002: return "macOS";
            default: return "Other";
        }
    }
}
