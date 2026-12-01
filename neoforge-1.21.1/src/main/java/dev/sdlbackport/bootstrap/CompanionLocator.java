package dev.sdlbackport.bootstrap;

import java.io.IOException;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.*;

/** Exposes the bundled normal mod while the outer JAR stays in the SERVICE layer. */
public final class CompanionLocator implements IModFileCandidateLocator {
    @Override public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        try (var stream = CompanionLocator.class.getResourceAsStream("/META-INF/sdlbackport/companion.jar")) {
            if (stream == null) throw new IOException("Missing bundled SDL Backport companion");
            var path = NativeBootstrap.extract(stream.readAllBytes(), "sdlbackport-companion.jar");
            pipeline.addPath(path, ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.ERROR);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot register SDL Backport in the mod list", e);
        }
    }
}
