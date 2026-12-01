package dev.sdlbackport;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import org.lwjgl.glfw.*;
import org.lwjgl.system.*;

/** Experimental: eliminate per-event native-to-Java callbacks for owned input. */
public final class BatchedInput {
    private static final int CAPACITY=256, STRIDE=64;
    private static final HashMap<Long,CallbackI[]> owners=new HashMap<>();
    private static final ByteBuffer buffer=ByteBuffer.allocateDirect(CAPACITY*STRIDE).order(ByteOrder.nativeOrder());
    private static long poll,prepare,register;
    private static boolean checked,polling,announced;
    private static int next,count;
    private static boolean available(){
        if(!checked){
            checked=true;
            long version=GLFW.getLibrary().getFunctionAddress("glfwSDLBatchVersion");
            if(version!=0&&JNI.invokeI(version)==1){
                poll=GLFW.getLibrary().getFunctionAddress("glfwSDLBatchPoll");
                prepare=GLFW.getLibrary().getFunctionAddress("glfwSDLBatchPrepare");
                register=GLFW.getLibrary().getFunctionAddress("glfwSDLBatchRegister");
            }
        }
        return poll!=0&&prepare!=0&&register!=0;
    }
    private static void own(long window,int type,CallbackI callback,long address){
        if(!InputCompatibility.batchingAllowed()||!available())return;
        owners.computeIfAbsent(window,w->new CallbackI[4])[type]=callback;
        JNI.invokePPV(window,type,address,register);
    }
    public static GLFWKeyCallback key(long w,GLFWKeyCallbackI cb){if(!InputCompatibility.batchingAllowed())return GLFW.glfwSetKeyCallback(w,cb);var wrapped=cb==null?null:GLFWKeyCallback.create(cb);var old=GLFW.glfwSetKeyCallback(w,wrapped);if(wrapped!=null)own(w,0,wrapped,wrapped.address());return old;}
    public static GLFWCursorPosCallback motion(long w,GLFWCursorPosCallbackI cb){if(!InputCompatibility.batchingAllowed())return GLFW.glfwSetCursorPosCallback(w,cb);var wrapped=cb==null?null:GLFWCursorPosCallback.create(cb);var old=GLFW.glfwSetCursorPosCallback(w,wrapped);if(wrapped!=null)own(w,1,wrapped,wrapped.address());return old;}
    public static GLFWMouseButtonCallback button(long w,GLFWMouseButtonCallbackI cb){if(!InputCompatibility.batchingAllowed())return GLFW.glfwSetMouseButtonCallback(w,cb);var wrapped=cb==null?null:GLFWMouseButtonCallback.create(cb);var old=GLFW.glfwSetMouseButtonCallback(w,wrapped);if(wrapped!=null)own(w,2,wrapped,wrapped.address());return old;}
    public static GLFWScrollCallback scroll(long w,GLFWScrollCallbackI cb){if(!InputCompatibility.batchingAllowed())return GLFW.glfwSetScrollCallback(w,cb);var wrapped=cb==null?null:GLFWScrollCallback.create(cb);var old=GLFW.glfwSetScrollCallback(w,wrapped);if(wrapped!=null)own(w,3,wrapped,wrapped.address());return old;}
    public static void poll(){
        if(!InputCompatibility.batchingAllowed()){GLFW.glfwPollEvents();return;}
        if(polling){drain();GLFW.glfwPollEvents();return;}
        if(!(EmberSettings.batchedInput||Boolean.getBoolean("emberSDL.batchInput"))||!available()){GLFW.glfwPollEvents();return;}
        if(!announced){announced=true;System.getLogger("Ember SDL").log(System.Logger.Level.INFO,"Batched input polling active: owned callbacks dispatch in Java; native safety checks retained");}
        polling=true;
        try{
            long address=MemoryUtil.memAddress(buffer);
            while((count=JNI.invokePI(address,CAPACITY,poll))>=0){next=0;drain();}
        }finally{polling=false;next=count=0;}
    }
    private static void drain(){
                long address=MemoryUtil.memAddress(buffer),cachedWindow=0;
                CallbackI[] callbacks=null;
                while(next<count){
                    int offset=next++*STRIDE;
                    if(JNI.invokePI(address+offset,prepare)==0)continue;
                    long window=buffer.getLong(offset);int type=buffer.getInt(offset+16);
                    if(window!=cachedWindow){callbacks=owners.get(window);cachedWindow=window;}if(callbacks==null)throw new IllegalStateException("Missing owned input callback");
                    switch(type){
                        case 0 -> ((GLFWKeyCallbackI)callbacks[0]).invoke(window,buffer.getInt(offset+20),buffer.getInt(offset+24),buffer.getInt(offset+28),buffer.getInt(offset+32));
                        case 1 -> ((GLFWCursorPosCallbackI)callbacks[1]).invoke(window,buffer.getDouble(offset+40),buffer.getDouble(offset+48));
                        case 2 -> ((GLFWMouseButtonCallbackI)callbacks[2]).invoke(window,buffer.getInt(offset+20),buffer.getInt(offset+24),buffer.getInt(offset+28));
                        case 3 -> ((GLFWScrollCallbackI)callbacks[3]).invoke(window,buffer.getDouble(offset+40),buffer.getDouble(offset+48));
                        default -> throw new IllegalStateException("Unknown event type");
                    }
                }
    }
}
