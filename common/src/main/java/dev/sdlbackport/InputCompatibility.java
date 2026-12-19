package dev.sdlbackport;

import java.lang.reflect.InvocationTargetException;
import java.util.logging.Logger;

/** Launch-scoped policy. No loader, Minecraft or LWJGL initialization. */
public final class InputCompatibility {
    private static volatile boolean ixeris;
    private InputCompatibility() {}

    public static synchronized void detectIxeris(boolean present) {
        if (present && !ixeris) {
            ixeris = true;
            Logger.getLogger("Ember SDL").info(
                "Ixeris compatibility active: Ixeris owns polling and callbacks; Ember batching is bypassed, including JVM overrides.");
        }
    }

    public static boolean ixerisPresent() { return ixeris; }
    public static boolean batchingAllowed() { return !ixeris; }

    public static void setupIxerisInput(Object manager, long window, boolean sdlActive) {
        if (sdlActive) {
            Logger.getLogger("Ember SDL").info(
                "Ixeris buffered input bypassed: SDL owns OS input; Ixeris threading remains active.");
            return;
        }
        // Optional dependency: preserve Ixeris behavior when Ember is disabled or
        // another GLFW library is selected. This runs once during game startup.
        try { manager.getClass().getMethod("setup", long.class).invoke(manager, window); }
        catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) throw (RuntimeException) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new IllegalStateException("Ixeris input initialization failed", cause);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException("Unsupported Ixeris input API", e); }
    }
}
