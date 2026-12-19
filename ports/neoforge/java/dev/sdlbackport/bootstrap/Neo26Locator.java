package dev.sdlbackport.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

public final class Neo26Locator implements IModFileCandidateLocator {
    @Override public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        if (!Neo26Bootstrap.isGameClient(FMLLoader.getCurrent().getProgramArgs().getArguments())) return;
        try (InputStream in = getClass().getResourceAsStream("/META-INF/sdlbackport/companion.jar")) {
            if (in == null) throw new IOException("Missing client companion");
            pipeline.addPath(NativeBootstrap.extract(in, "ember-sdl-companion.jar"),
                    ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.ERROR);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot register Ember SDL", e);
        }
    }
}
