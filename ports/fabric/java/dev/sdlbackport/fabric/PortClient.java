package dev.sdlbackport.fabric;

import dev.sdlbackport.EmberSettings;
import dev.sdlbackport.InputCompatibility;
import dev.sdlbackport.LoaderCompat;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class PortClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        InputCompatibility.detectIxeris(LoaderCompat.hasIxeris());
        EmberSettings.initializeFileOnly(FabricLoader.getInstance().getConfigDir());
    }
}
