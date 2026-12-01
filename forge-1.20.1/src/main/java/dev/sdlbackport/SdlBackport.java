package dev.sdlbackport;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;
@Mod("sdlbackport")
public final class SdlBackport {
    public SdlBackport() { DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> Client::initialize); }
    private static final class Client {
        static void initialize() {
            dev.sdlbackport.InputCompatibility.detectIxeris(dev.sdlbackport.LoaderCompat.hasIxeris());
        EmberSettings.initialize(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get(),
                () -> net.minecraft.client.Minecraft.getInstance().options.enableVsync().get());
            net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(
                net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new EmberScreen(parent)));
            System.getLogger("Ember SDL").log(System.Logger.Level.INFO,
                "Ember SDL by GlitchSlayed: " + (EmberSettings.active() ? "SDL active" : "SDL inactive (disabled or GLFW override)"));
        }
    }
}
