package dev.sdlbackport.bootstrap;
import net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper;
public final class SdlBootstrap implements GraphicsBootstrapper {
    @Override public String name() { return "Ember SDL"; }
    @Override public void bootstrap(String[] args) { if (NativeBootstrap.isClient(args)) NativeBootstrap.prepare(true, NativeBootstrap.gameConfig(args)); }
}
