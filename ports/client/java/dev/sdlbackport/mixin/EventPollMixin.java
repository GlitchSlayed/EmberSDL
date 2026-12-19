package dev.sdlbackport.mixin;

import dev.sdlbackport.BatchedInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Old RenderSystem polls in flipFrame. Later clients have a dedicated pollEvents method. */
@Mixin(targets = "com.mojang.blaze3d.systems.RenderSystem", remap = false)
public abstract class EventPollMixin {
    @Redirect(method = {"flipFrame", "pollEvents"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwPollEvents()V", remap = false),
            require = 0)
    private static void emberSDL$poll() { BatchedInput.poll(); }
}
