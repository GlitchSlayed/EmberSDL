package dev.sdlbackport;
import java.lang.reflect.InvocationTargetException;

/** Launch-scoped policy. No loader, Minecraft or LWJGL initialization. */
public final class InputCompatibility {
    private static volatile boolean ixeris;
    private InputCompatibility() {}
    public static synchronized void detectIxeris(boolean present) {
        if (present && !ixeris) {
            ixeris = true;
            System.getLogger("Ember SDL").log(System.Logger.Level.INFO,
                "Ixeris compatibility active: Ixeris owns polling and callbacks; Ember batching is bypassed, including JVM overrides.");
        }
    }
    public static boolean ixerisPresent() { return ixeris; }
    public static boolean batchingAllowed() { return !ixeris; }

    public static void setupIxerisInput(Object manager, long window, boolean sdlActive) {
        if (sdlActive) {
            System.getLogger("Ember SDL").log(System.Logger.Level.INFO,
                "Ixeris buffered input bypassed: SDL owns OS input; Ixeris threading remains active.");
            return;
        }
        // Optional dependency: preserve Ixeris behavior when Ember is disabled or
        // another GLFW library is selected. This runs once during game startup.
        try { manager.getClass().getMethod("setup", long.class).invoke(manager, window); }
        catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException cause) throw cause;
            if (e.getCause() instanceof Error cause) throw cause;
            throw new IllegalStateException("Ixeris input initialization failed", e.getCause());
        } catch (ReflectiveOperationException e) { throw new IllegalStateException("Unsupported Ixeris input API", e); }
    }
}
