package dev.sdlbackport.fabric;
import dev.sdlbackport.EmberSettings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
public final class EmberFabric implements ClientModInitializer {
    @Override public void onInitializeClient() {
        dev.sdlbackport.InputCompatibility.detectIxeris(dev.sdlbackport.LoaderCompat.hasIxeris());
        EmberSettings.initialize(FabricLoader.getInstance().getConfigDir(), () -> Minecraft.getInstance().options.enableVsync().get());
        System.getLogger("Ember SDL").log(System.Logger.Level.INFO,
            "Ember SDL by GlitchSlayed: " + (EmberSettings.active() ? "SDL active" : "SDL inactive (disabled or GLFW override)"));
    }
}
