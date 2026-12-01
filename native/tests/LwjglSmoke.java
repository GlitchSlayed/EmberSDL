import org.lwjgl.glfw.*;
import org.lwjgl.opengl.*;
public class LwjglSmoke {
 public static void main(String[] args) {
  GLFWErrorCallback error=GLFWErrorCallback.createPrint(System.err);
  GLFW.glfwSetErrorCallback(error);
  if(!GLFW.glfwInit())throw new AssertionError("init");
  long w=GLFW.glfwCreateWindow(320,240,"LWJGL SDL test",0,0);
  if(w==0)throw new AssertionError("window");
  GLFW.glfwMakeContextCurrent(w);
  GL.createCapabilities();
  GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
  GLFW.glfwPollEvents();GLFW.glfwSwapBuffers(w);
  Callbacks.glfwFreeCallbacks(w);
  GLFW.glfwDestroyWindow(w);GLFW.glfwTerminate();
  GLFW.glfwSetErrorCallback(null);error.free();
  System.out.println("PASS: LWJGL 3.3.3 native binding, GL capabilities/render, callback cleanup");
 }
}
