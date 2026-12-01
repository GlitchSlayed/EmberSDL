package dev.sdlbackport;

import net.neoforged.fml.common.Mod;
import net.neoforged.api.distmarker.Dist;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

@Mod(value = "sdlbackport", dist = Dist.CLIENT)
public final class SdlBackport {
    public SdlBackport(net.neoforged.fml.ModContainer container) {
        dev.sdlbackport.InputCompatibility.detectIxeris(dev.sdlbackport.LoaderCompat.hasIxeris());
        EmberSettings.initialize(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get(), () -> net.minecraft.client.Minecraft.getInstance().options.enableVsync().get());
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class, (mod, parent) -> new EmberScreen(parent));
        String backend = GLFW.glfwGetVersionString();
        var logger = LoggerFactory.getLogger(SdlBackport.class);
        if (backend != null && backend.contains("SDL3 backport")) {
            logger.info("SDL Backport ACTIVE — by GlitchSlayed — native backend: {}", backend);
        } else {
            logger.warn("SDL Backport INACTIVE — by GlitchSlayed — native backend: {}. The mod is installed but SDL is not active. Check for sdlbackport.disabled or a launcher GLFW override.", backend);
        }
    }
}
