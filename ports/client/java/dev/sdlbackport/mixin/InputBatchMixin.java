package dev.sdlbackport.mixin;

import dev.sdlbackport.BatchedInput;
import org.lwjgl.glfw.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * This is a soft multi-target: only one runtime name is present. Select the
 * exact LWJGL call in the input utility, not a Minecraft method descriptor
 * that changes from intermediary/SRG to unobfuscated names. No remapper.
 */
@Pseudo
@Mixin(targets = {"net.minecraft.class_3675", "com.mojang.blaze3d.platform.InputConstants"}, remap = false)
public abstract class InputBatchMixin {
    @Redirect(method = "*", at = @At(value = "INVOKE", remap = false,
            target = "Lorg/lwjgl/glfw/GLFW;glfwSetKeyCallback(JLorg/lwjgl/glfw/GLFWKeyCallbackI;)Lorg/lwjgl/glfw/GLFWKeyCallback;"), require = 0)
    private static GLFWKeyCallback emberSDL$key(long window, GLFWKeyCallbackI cb) {
        return BatchedInput.key(window, cb);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", remap = false,
            target = "Lorg/lwjgl/glfw/GLFW;glfwSetCursorPosCallback(JLorg/lwjgl/glfw/GLFWCursorPosCallbackI;)Lorg/lwjgl/glfw/GLFWCursorPosCallback;"), require = 0)
    private static GLFWCursorPosCallback emberSDL$motion(long window, GLFWCursorPosCallbackI cb) {
        return BatchedInput.motion(window, cb);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", remap = false,
            target = "Lorg/lwjgl/glfw/GLFW;glfwSetMouseButtonCallback(JLorg/lwjgl/glfw/GLFWMouseButtonCallbackI;)Lorg/lwjgl/glfw/GLFWMouseButtonCallback;"), require = 0)
    private static GLFWMouseButtonCallback emberSDL$button(long window, GLFWMouseButtonCallbackI cb) {
        return BatchedInput.button(window, cb);
    }

    @Redirect(method = "*", at = @At(value = "INVOKE", remap = false,
            target = "Lorg/lwjgl/glfw/GLFW;glfwSetScrollCallback(JLorg/lwjgl/glfw/GLFWScrollCallbackI;)Lorg/lwjgl/glfw/GLFWScrollCallback;"), require = 0)
    private static GLFWScrollCallback emberSDL$scroll(long window, GLFWScrollCallbackI cb) {
        return BatchedInput.scroll(window, cb);
    }
}
