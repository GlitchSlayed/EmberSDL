import org.lwjgl.glfw.*;
import org.lwjgl.opengl.*;
class DropInSmoke {
 public static void main(String[] args) {
  if(System.getProperty("org.lwjgl.glfw.libname")!=null)throw new AssertionError("Test must start without native override");
  var bootstrap=java.util.ServiceLoader.load(net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper.class).stream()
    .map(java.util.ServiceLoader.Provider::get).filter(b->b.name().equals("Ember SDL")).findFirst().orElseThrow();
  bootstrap.bootstrap(new String[]{"--launchTarget","forgeclient"});
  if(System.getProperty("org.lwjgl.glfw.libname")==null)throw new AssertionError("Bootstrap did not select native");
  if(!GLFW.glfwGetVersionString().contains("SDL3 backport"))throw new AssertionError("Wrong native library loaded");
  long configure=GLFW.getLibrary().getFunctionAddress("glfwSDLConfigure");
  if(configure==0)throw new AssertionError("Missing configuration API");
  org.lwjgl.system.JNI.invokeV(1,2,configure);
  org.lwjgl.system.JNI.invokeV(0,0,configure);
  for(String platform:new String[]{"X11","Wayland","Win32","Cocoa"}) {
   try{Class.forName("org.lwjgl.glfw.GLFWNative"+platform+"$Functions");}
   catch(ClassNotFoundException e){throw new AssertionError(e);}
  }
  GLFWErrorCallback error=GLFWErrorCallback.createPrint(System.err);
  GLFW.glfwSetErrorCallback(error);
  if(!GLFW.glfwInit())throw new AssertionError("init");
  long w=GLFW.glfwCreateWindow(320,240,"LWJGL SDL test",0,0);
  if(w==0)throw new AssertionError("window");
  GLFW.glfwMakeContextCurrent(w);
  GL.createCapabilities();
  long queue=GLFW.getLibrary().getFunctionAddress("glfwSDLSetQueueLimit");
  long status=GLFW.getLibrary().getFunctionAddress("glfwSDLGetQueueLimitStatus");
  if(queue==0||status==0)throw new AssertionError("Missing queue limiter API");
  if(org.lwjgl.system.JNI.invokeI(status)!=0)throw new AssertionError("Limiter must default off");
  org.lwjgl.system.JNI.invokeV(1,queue);
  for(int i=0;i<3;i++){
   GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
   GLFW.glfwPollEvents();GLFW.glfwSwapBuffers(w);
  }
  if(org.lwjgl.system.JNI.invokeI(status)!=1)throw new AssertionError("Limiter failed with real GL fences");
  org.lwjgl.system.JNI.invokeV(0,queue);
  if(org.lwjgl.system.JNI.invokeI(status)!=0)throw new AssertionError("Disable failed");
  GLFW.glfwSwapBuffers(w);
  if(GL11.glGetError()!=GL11.GL_NO_ERROR)throw new AssertionError("GL error after limiter");
  Callbacks.glfwFreeCallbacks(w);
  GLFW.glfwDestroyWindow(w);GLFW.glfwTerminate();
  GLFW.glfwSetErrorCallback(null);error.free();
  System.out.println("PASS: LWJGL native bindings, GPU fence enable/render/disable, GL error check, callback cleanup");
 }
}
