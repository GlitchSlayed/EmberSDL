package dev.sdlbackport.bootstrap;

import java.util.Optional;
import java.util.function.*;
import net.minecraftforge.fml.loading.ImmediateWindowProvider;
import net.minecraftforge.fml.earlydisplay.DisplayWindow;

/** A pass-through for Forge 47.4.29's default early window, selected from the
 * SERVICE layer before its BOOT-layer provider. The default name is intentional:
 * installing/removing this JAR must not rewrite the user's provider configuration.
 * Do not subclass DisplayWindow: its module-read handoff uses getClass().getModule()
 * and must execute on an actual instance belonging to Forge's own module. */
public final class EmberEarlyWindow implements ImmediateWindowProvider {
    private DisplayWindow delegate;
    @Override public String name() { return "fmlearlywindow"; }
    @Override public Runnable initialize(String[] arguments) {
        NativeBootstrap.prepare(true, NativeBootstrap.gameConfig(arguments));
        delegate = new DisplayWindow();
        return delegate.initialize(arguments);
    }
    @Override public void updateFramebufferSize(IntConsumer width, IntConsumer height) {
        delegate.updateFramebufferSize(width, height);
    }
    @Override public long setupMinecraftWindow(IntSupplier width, IntSupplier height, Supplier<String> title, LongSupplier monitor) {
        return delegate.setupMinecraftWindow(width, height, title, monitor);
    }
    @Override public boolean positionWindow(Optional<Object> monitor, IntConsumer width, IntConsumer height, IntConsumer x, IntConsumer y) {
        return delegate.positionWindow(monitor, width, height, x, y);
    }
    @Override public <T> Supplier<T> loadingOverlay(Supplier<?> mc, Supplier<?> reload, Consumer<Optional<Throwable>> error, boolean fade) {
        return delegate.loadingOverlay(mc, reload, error, fade);
    }
    @Override public void updateModuleReads(ModuleLayer layer) { delegate.updateModuleReads(layer); }
    @Override public void periodicTick() { delegate.periodicTick(); }
    @Override public String getGLVersion() { return delegate.getGLVersion(); }
}
