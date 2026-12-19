package dev.sdlbackport;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

/** Only discovered on the client by Forge18Locator. */
@Mod("sdlbackport")
public final class SdlBackport {
    public SdlBackport() {
        InputCompatibility.detectIxeris(LoaderCompat.hasIxeris());
        EmberSettings.initializeFileOnly(FMLPaths.CONFIGDIR.get());
    }
}
