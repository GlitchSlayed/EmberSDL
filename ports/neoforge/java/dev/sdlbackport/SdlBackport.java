package dev.sdlbackport;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;

@Mod(value = "sdlbackport", dist = Dist.CLIENT)
public final class SdlBackport {
    public SdlBackport() {
        InputCompatibility.detectIxeris(LoaderCompat.hasIxeris());
        EmberSettings.initializeFileOnly(FMLPaths.CONFIGDIR.get());
    }
}
