import dev.sdlbackport.BatchedInput;
import org.lwjgl.glfw.*;
import org.lwjgl.system.*;
import java.nio.*;
class BatchJavaSmoke {
 public static void main(String[] args) throws Exception {
  boolean compatibility=args.length>0;
  if(compatibility)dev.sdlbackport.InputCompatibility.detectIxeris(true);
  System.setProperty("emberSDL.batchInput","true");
  if(!GLFW.glfwInit())throw new AssertionError();
  long w=GLFW.glfwCreateWindow(320,240,"batch",0,0);
  if(w==0)throw new AssertionError();GLFW.glfwPollEvents();
  int[] count={0};BatchedInput.motion(w,(window,x,y)->{count[0]++;if(x!=count[0])throw new AssertionError(x+" != "+count[0]);});
  long getWindows=GLFW.getLibrary().getFunctionAddress("SDL_GetWindows");
  long getID=GLFW.getLibrary().getFunctionAddress("SDL_GetWindowID");
  long list=JNI.invokePP(0L,getWindows);long s=MemoryUtil.memGetAddress(list);
  int id=JNI.invokePI(s,getID);JNI.invokePV(list,GLFW.getLibrary().getFunctionAddress("SDL_free"));
  if(id==0)throw new AssertionError("Window ID");
  long push=GLFW.getLibrary().getFunctionAddress("SDL_PushEvent");
  ByteBuffer e=ByteBuffer.allocateDirect(128).order(ByteOrder.nativeOrder());
  e.putInt(0,0x400);e.putInt(16,id);
  for(int i=1;i<=8000;i++){e.putFloat(28,i);if(JNI.invokePI(MemoryUtil.memAddress(e),push)==0)throw new AssertionError();}
  BatchedInput.poll();if(count[0]!=8000)throw new AssertionError(count[0]);
  if(compatibility){
   // Push one more event and ask the native batch API directly: an owned callback
   // would return a record. Compatibility registration must use native dispatch.
   e.putFloat(28,8001);JNI.invokePI(MemoryUtil.memAddress(e),push);
   ByteBuffer records=ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder());
   int result=JNI.invokePI(MemoryUtil.memAddress(records),1,GLFW.getLibrary().getFunctionAddress("glfwSDLBatchPoll"));
   if(result!=0||count[0]!=8001)throw new AssertionError("Compatibility callback claimed by batch API");
   var pollField=BatchedInput.class.getDeclaredField("poll");pollField.setAccessible(true);
   if(pollField.getLong(null)!=0)throw new AssertionError("Compatibility path resolved direct batch polling");
  }
  Callbacks.glfwFreeCallbacks(w);GLFW.glfwDestroyWindow(w);GLFW.glfwTerminate();
  System.out.println(compatibility?"PASS Ixeris policy: legacy callback delivery, no batch ownership, JVM override bypassed":"PASS Java batch drain: 8000 ordered direct callbacks");
  System.out.flush();
  System.exit(0);
 }
}
