package dev.sdlbackport.bootstrap;
import java.nio.file.*;
import java.util.ServiceLoader;
import net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper;
public final class BootstrapTest {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args) throws Exception {
        check(NativeBootstrap.isClient(new String[]{"--launchTarget","forgeclient"}));
        check(NativeBootstrap.isClient(new String[]{"--launchTarget=forgeclientuserdev"}));
        check(!NativeBootstrap.isClient(new String[]{"--launchTarget","forgeserver"}));
        check(!NativeBootstrap.isClient(new String[]{}));
        check(NativeBootstrap.platform("Windows 11","amd64").equals("windows-x86_64"));
        check(NativeBootstrap.platform("Mac OS X","aarch64").equals("macos-arm64"));
        check(NativeBootstrap.platform("Linux","x86_64").equals("linux-x86_64"));
        for(String bsd:new String[]{"FreeBSD","OpenBSD","NetBSD"}) {
            try {NativeBootstrap.platform(bsd,"amd64");throw new AssertionError();}catch(IllegalStateException expected){}
            try {NativeBootstrap.platform(bsd,"aarch64");throw new AssertionError();}catch(IllegalStateException expected){}
        }
        try {NativeBootstrap.platform("Linux","riscv64");throw new AssertionError();}catch(IllegalStateException expected){}
        byte[] content={1,2,3,4};
        Path first=NativeBootstrap.extract(content,"test.bin"), second=NativeBootstrap.extract(content,"test.bin");
        check(!first.equals(second));check(java.util.Arrays.equals(content,Files.readAllBytes(first)));
        SdlBootstrap b=new SdlBootstrap();
        System.clearProperty("org.lwjgl.glfw.libname");
        b.bootstrap(new String[]{"--launchTarget","forgeserver"});check(System.getProperty("org.lwjgl.glfw.libname")==null);
        System.setProperty("org.lwjgl.glfw.libname","explicit-override");
        b.bootstrap(new String[]{"--launchTarget","forgeclient"});check(System.getProperty("org.lwjgl.glfw.libname").equals("explicit-override"));
        System.clearProperty("org.lwjgl.glfw.libname");System.setProperty("sdlbackport.disabled","true");
        b.bootstrap(new String[]{"--launchTarget","forgeclient"});check(System.getProperty("org.lwjgl.glfw.libname")==null);
        System.clearProperty("sdlbackport.disabled");
        check(ServiceLoader.load(GraphicsBootstrapper.class).stream().anyMatch(p->p.type()==SdlBootstrap.class));
        System.out.println("PASS bootstrap selection, server skip, overrides, service discovery, isolated extraction");
    }
}
