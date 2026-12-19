package dev.sdlbackport.bootstrap;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileModLocator;
public final class ForgeCompanionLocator extends AbstractJarFileModLocator {
    @Override public String name() { return "Ember SDL companion"; }
    @Override public void initArguments(Map<String, ?> arguments) {
        // Fallback when Forge's early window is disabled. No game/LWJGL classes here.
        boolean client = NativeBootstrap.isClient(new String[]{"--launchTarget", String.valueOf(arguments.get("launchTarget"))});
        if (!client || Boolean.getBoolean("sdlbackport.disabled") || System.getProperty("org.lwjgl.glfw.libname") != null) return;
        if (net.minecraftforge.fml.loading.FMLConfig.getBoolConfigValue(net.minecraftforge.fml.loading.FMLConfig.ConfigValue.EARLY_WINDOW_CONTROL)) {
            // Another early-window provider may already have loaded GLFW. Never switch late.
            System.getLogger("Ember SDL").log(System.Logger.Level.WARNING,
                "SDL was not selected by the early window. Keeping the existing GLFW backend; check early-window provider conflicts.");
            return;
        }
        NativeBootstrap.prepare(true, net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get());
    }
    @Override public Stream<Path> scanCandidates() {
        try (var stream = getClass().getResourceAsStream("/META-INF/sdlbackport/companion.jar")) {
            if (stream == null) throw new java.io.IOException("Missing Ember SDL companion");
            return Stream.of(NativeBootstrap.extract(stream, "ember-sdl-companion.jar"));
        } catch (java.io.IOException e) { throw new IllegalStateException("Cannot register Ember SDL", e); }
    }
}
