package dev.sdlbackport.mixin;
import dev.sdlbackport.BatchedInput;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(value=InputConstants.class)
public class InputBatchMixin {
 @Redirect(method="setupKeyboardCallbacks",at=@At(value="INVOKE",remap=false,target="Lorg/lwjgl/glfw/GLFW;glfwSetKeyCallback(JLorg/lwjgl/glfw/GLFWKeyCallbackI;)Lorg/lwjgl/glfw/GLFWKeyCallback;"),require=0)
 private static GLFWKeyCallback key(long w,GLFWKeyCallbackI c){return BatchedInput.key(w,c);}
 @Redirect(method="setupMouseCallbacks",at=@At(value="INVOKE",remap=false,target="Lorg/lwjgl/glfw/GLFW;glfwSetCursorPosCallback(JLorg/lwjgl/glfw/GLFWCursorPosCallbackI;)Lorg/lwjgl/glfw/GLFWCursorPosCallback;"),require=0)
 private static GLFWCursorPosCallback motion(long w,GLFWCursorPosCallbackI c){return BatchedInput.motion(w,c);}
 @Redirect(method="setupMouseCallbacks",at=@At(value="INVOKE",remap=false,target="Lorg/lwjgl/glfw/GLFW;glfwSetMouseButtonCallback(JLorg/lwjgl/glfw/GLFWMouseButtonCallbackI;)Lorg/lwjgl/glfw/GLFWMouseButtonCallback;"),require=0)
 private static GLFWMouseButtonCallback button(long w,GLFWMouseButtonCallbackI c){return BatchedInput.button(w,c);}
 @Redirect(method="setupMouseCallbacks",at=@At(value="INVOKE",remap=false,target="Lorg/lwjgl/glfw/GLFW;glfwSetScrollCallback(JLorg/lwjgl/glfw/GLFWScrollCallbackI;)Lorg/lwjgl/glfw/GLFWScrollCallback;"),require=0)
 private static GLFWScrollCallback scroll(long w,GLFWScrollCallbackI c){return BatchedInput.scroll(w,c);}
}
