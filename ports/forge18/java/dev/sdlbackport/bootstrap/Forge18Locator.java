package dev.sdlbackport.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileModLocator;

/** Forge 40 uses NoVisualization. Discovery precedes the first game GLFW call. */
public final class Forge18Locator extends AbstractJarFileModLocator {
    private boolean client;

    @Override public String name() { return "Ember SDL (Forge 40)"; }

    @Override public void initArguments(Map<String, ?> args) {
        client = NativeBootstrap.isForgeClient(String.valueOf(args.get("launchTarget")));
        if (client) NativeBootstrap.prepare(true, FMLPaths.CONFIGDIR.get());
    }

    @Override public Stream<Path> scanCandidates() {
        if (!client) return Stream.empty();
        try (InputStream in = getClass().getResourceAsStream("/META-INF/sdlbackport/companion.jar")) {
            if (in == null) throw new IOException("Missing client companion");
            return Stream.of(NativeBootstrap.extract(in, "ember-sdl-companion.jar"));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot register Ember SDL", e);
        }
    }
}
