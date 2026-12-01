package dev.sdlbackport.mixin;
import dev.sdlbackport.BatchedInput;
import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
// Blaze3D RenderSystem and pollEvents keep their names in production.
@Mixin(value=RenderSystem.class,remap=false)
public class EventPollMixin {
 @Redirect(method="pollEvents",at=@At(value="INVOKE",remap=false,target="Lorg/lwjgl/glfw/GLFW;glfwPollEvents()V"),require=0)
 private static void poll(){BatchedInput.poll();}
}
