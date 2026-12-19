package dev.sdlbackport;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.logging.Logger;
import org.lwjgl.glfw.*;
import org.lwjgl.system.*;

/** Optional callback batching. All methods run on the event owner thread. */
public final class BatchedInput {
    private static final int CAPACITY = 256, STRIDE = 64;
    private static final HashMap<Long, CallbackI[]> owners = new HashMap<>();
    private static long poll, prepare, register;
    private static boolean checked, polling, announced;
    private static int next, count;

    // Do not allocate an off-heap buffer on the stock GLFW or Ixeris path.
    private static class Storage {
        static final ByteBuffer BUFFER = ByteBuffer.allocateDirect(CAPACITY * STRIDE).order(ByteOrder.nativeOrder());
        static final long ADDRESS = MemoryUtil.memAddress(BUFFER);
    }

    private BatchedInput() {}

    private static boolean available() {
        if (!checked) {
            checked = true;
            long version = GLFW.getLibrary().getFunctionAddress("glfwSDLBatchVersion");
            if (version != 0 && JNI.invokeI(version) == 1) {
                poll = GLFW.getLibrary().getFunctionAddress("glfwSDLBatchPoll");
                prepare = GLFW.getLibrary().getFunctionAddress("glfwSDLBatchPrepare");
                register = GLFW.getLibrary().getFunctionAddress("glfwSDLBatchRegister");
            }
        }
        return poll != 0 && prepare != 0 && register != 0;
    }

    private static void own(long window, int type, CallbackI callback) {
        if (callback == null) {
            // The native setter already cleared batch_expected for this slot.
            CallbackI[] slots = owners.get(window);
            if (slots == null) return;
            slots[type] = null;
            for (CallbackI entry : slots) if (entry != null) return;
            owners.remove(window);
            return;
        }
        owners.computeIfAbsent(window, w -> new CallbackI[4])[type] = callback;
        JNI.invokePPV(window, type, callback.address(), register);
    }

    public static GLFWKeyCallback key(long window, GLFWKeyCallbackI callback) {
        if (!InputCompatibility.batchingAllowed() || !available())
            return GLFW.glfwSetKeyCallback(window, callback);
        GLFWKeyCallback wrapped = callback == null ? null : GLFWKeyCallback.create(callback);
        GLFWKeyCallback previous = GLFW.glfwSetKeyCallback(window, wrapped);
        own(window, 0, wrapped);
        return previous;
    }

    public static GLFWCursorPosCallback motion(long window, GLFWCursorPosCallbackI callback) {
        if (!InputCompatibility.batchingAllowed() || !available())
            return GLFW.glfwSetCursorPosCallback(window, callback);
        GLFWCursorPosCallback wrapped = callback == null ? null : GLFWCursorPosCallback.create(callback);
        GLFWCursorPosCallback previous = GLFW.glfwSetCursorPosCallback(window, wrapped);
        own(window, 1, wrapped);
        return previous;
    }

    public static GLFWMouseButtonCallback button(long window, GLFWMouseButtonCallbackI callback) {
        if (!InputCompatibility.batchingAllowed() || !available())
            return GLFW.glfwSetMouseButtonCallback(window, callback);
        GLFWMouseButtonCallback wrapped = callback == null ? null : GLFWMouseButtonCallback.create(callback);
        GLFWMouseButtonCallback previous = GLFW.glfwSetMouseButtonCallback(window, wrapped);
        own(window, 2, wrapped);
        return previous;
    }

    public static GLFWScrollCallback scroll(long window, GLFWScrollCallbackI callback) {
        if (!InputCompatibility.batchingAllowed() || !available())
            return GLFW.glfwSetScrollCallback(window, callback);
        GLFWScrollCallback wrapped = callback == null ? null : GLFWScrollCallback.create(callback);
        GLFWScrollCallback previous = GLFW.glfwSetScrollCallback(window, wrapped);
        own(window, 3, wrapped);
        return previous;
    }

    public static void poll() {
        if (!InputCompatibility.batchingAllowed()) { GLFW.glfwPollEvents(); return; }
        if (polling) { drain(); GLFW.glfwPollEvents(); return; }
        if (!(EmberSettings.batchedInput || Boolean.getBoolean("emberSDL.batchInput")) || !available()) {
            GLFW.glfwPollEvents();
            return;
        }
        if (!announced) {
            announced = true;
            Logger.getLogger("Ember SDL").info("Batched input polling active: Java dispatch with native ownership checks");
        }
        polling = true;
        try {
            while ((count = JNI.invokePI(Storage.ADDRESS, CAPACITY, poll)) >= 0) {
                if (count > CAPACITY) throw new IllegalStateException("Invalid native batch size: " + count);
                next = 0;
                drain();
            }
        } finally {
            polling = false;
            next = count = 0;
        }
    }

    private static void drain() {
        ByteBuffer buffer = Storage.BUFFER;
        long cachedWindow = 0;
        CallbackI[] callbacks = null;
        while (next < count) {
            int offset = next++ * STRIDE;
            if (JNI.invokePI(Storage.ADDRESS + offset, prepare) == 0) continue;
            long window = buffer.getLong(offset);
            int type = buffer.getInt(offset + 16);
            if (window != cachedWindow || callbacks == null || type < 0 || type >= 4 || callbacks[type] == null) {
                callbacks = owners.get(window);
                cachedWindow = window;
            }
            if (callbacks == null || type < 0 || type >= 4 || callbacks[type] == null)
                throw new IllegalStateException("Missing owned input callback, type " + type);
            switch (type) {
                case 0:
                    ((GLFWKeyCallbackI) callbacks[0]).invoke(window, buffer.getInt(offset + 20), buffer.getInt(offset + 24),
                            buffer.getInt(offset + 28), buffer.getInt(offset + 32));
                    break;
                case 1:
                    ((GLFWCursorPosCallbackI) callbacks[1]).invoke(window, buffer.getDouble(offset + 40), buffer.getDouble(offset + 48));
                    break;
                case 2:
                    ((GLFWMouseButtonCallbackI) callbacks[2]).invoke(window, buffer.getInt(offset + 20), buffer.getInt(offset + 24),
                            buffer.getInt(offset + 28));
                    break;
                case 3:
                    ((GLFWScrollCallbackI) callbacks[3]).invoke(window, buffer.getDouble(offset + 40), buffer.getDouble(offset + 48));
                    break;
                default: throw new AssertionError(type);
            }
        }
    }
}
