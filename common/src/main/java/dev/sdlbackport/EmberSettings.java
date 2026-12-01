package dev.sdlbackport;

import java.nio.file.*;
import java.util.Properties;
import java.io.IOException;
import java.util.function.BooleanSupplier;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.JNI;

public final class EmberSettings {
    public static boolean adaptive;
    public static boolean batchedInput;
    public static boolean queueLimit;
    public static int monitor;
    public static String error="";
    public static final String[] MONITORS={"Auto (Wayland: current)","Current display","Primary display","Minecraft choice"};
    private static Path configDirectory = Path.of("config");
    private static BooleanSupplier vsync = () -> true;
    public static void initialize(Path directory, BooleanSupplier gameVsync) {
        configDirectory = directory;
        vsync = gameVsync;
        load();
    }
    private static Path file(){return configDirectory.resolve("ember-sdl.properties");}
    public static void load(){
        Properties p=new Properties();
        if(Files.exists(file()))try(var in=Files.newInputStream(file())){p.load(in);}
        catch(IOException|IllegalArgumentException e){error="Could not read settings; using defaults.";}
        batchedInput=Boolean.parseBoolean(p.getProperty("batchedInput","false"));
        queueLimit=Boolean.parseBoolean(p.getProperty("gpuQueueLimit","false"));
        adaptive=Boolean.parseBoolean(p.getProperty("adaptiveVsync","false"));
        try{monitor=Math.max(0,Math.min(3,Integer.parseInt(p.getProperty("fullscreenDisplay","0"))));}
        catch(NumberFormatException e){monitor=0;}
        apply(false);
    }
    public static boolean active(){String v=GLFW.glfwGetVersionString();return v!=null&&v.contains("SDL3 backport");}
    public static boolean configurable(){return active()&&GLFW.getLibrary().getFunctionAddress("glfwSDLConfigure")!=0;}
    public static boolean queueConfigurable(){return active()&&GLFW.getLibrary().getFunctionAddress("glfwSDLSetQueueLimit")!=0;}
    public static int queueStatus(){
        long address=active()?GLFW.getLibrary().getFunctionAddress("glfwSDLGetQueueLimitStatus"):0;
        return address==0?-1:JNI.invokeI(address);
    }
    public static void apply(boolean refreshVsync){
        if(!configurable())return;
        JNI.invokeV(adaptive?1:0,monitor,GLFW.getLibrary().getFunctionAddress("glfwSDLConfigure"));
        if(queueConfigurable())JNI.invokeV(queueLimit?1:0,GLFW.getLibrary().getFunctionAddress("glfwSDLSetQueueLimit"));
        if(refreshVsync)GLFW.glfwSwapInterval(vsync.getAsBoolean()?1:0);
    }
    public static boolean save(){
        Properties p=new Properties();p.setProperty("batchedInput",Boolean.toString(batchedInput));p.setProperty("gpuQueueLimit",Boolean.toString(queueLimit));p.setProperty("adaptiveVsync",Boolean.toString(adaptive));p.setProperty("fullscreenDisplay",Integer.toString(monitor));
        Path tmp=null;
        try{
            Files.createDirectories(file().getParent());tmp=Files.createTempFile(file().getParent(),"ember-sdl-",".tmp");
            try(var out=Files.newOutputStream(tmp)){p.store(out,"Ember SDL — GlitchSlayed");}
            try{Files.move(tmp,file(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp,file(),StandardCopyOption.REPLACE_EXISTING);}
            error="";apply(true);return true;
        }catch(IOException e){error="Could not save settings. Check config folder permissions.";return false;}
        finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(IOException ignored){}}
    }
    public static String driver(){
        // Minecraft 1.20.1 ships LWJGL 3.3.1, before GLFW 3.4 platform bindings.
        long address=GLFW.getLibrary().getFunctionAddress("glfwGetPlatform");
        if(address==0)return "Unknown";
        return switch(JNI.invokeI(address)){
            case 0x00060003 -> "Wayland"; case 0x00060004 -> "X11";
            case 0x00060001 -> "Windows"; case 0x00060002 -> "macOS"; default -> "Other";
        };
    }
}
