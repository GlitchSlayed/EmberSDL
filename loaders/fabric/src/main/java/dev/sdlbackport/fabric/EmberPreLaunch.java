package dev.sdlbackport.fabric;
import dev.sdlbackport.bootstrap.NativeBootstrap;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
public final class EmberPreLaunch implements PreLaunchEntrypoint {
    @Override public void onPreLaunch() {
        FabricLoader loader = FabricLoader.getInstance();
        if (loader.getEnvironmentType() == EnvType.CLIENT) NativeBootstrap.prepare(true, loader.getConfigDir());
    }
}
