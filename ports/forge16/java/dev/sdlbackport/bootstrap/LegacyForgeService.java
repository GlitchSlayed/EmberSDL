package dev.sdlbackport.bootstrap;

import cpw.mods.modlauncher.api.IEnvironment;
import cpw.mods.modlauncher.api.ITransformationService;
import cpw.mods.modlauncher.api.ITransformer;
import dev.sdlbackport.EmberSettings;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * ModLauncher 8 calls argumentValues after publishing LAUNCHTARGET, before
 * initializing ANY service. FML's initialize can already create the GL splash.
 * A normal @Mod or an initialize hook would therefore be too late. No bytecode
 * is transformed and no game classes are requested from this class loader.
 */
public final class LegacyForgeService implements ITransformationService {
    private IEnvironment environment;
    private Path config;

    @Override public String name() { return "embersdl"; }

    @Override public void onLoad(IEnvironment env, Set<String> services) {
        environment = env;
    }

    @Override public void argumentValues(OptionResult options) {
        String target = environment.getProperty(IEnvironment.Keys.LAUNCHTARGET.get()).orElse("");
        if (!"fmlclient".equals(target) && !"fmlclientuserdev".equals(target)
                && !"fmlclientdev".equals(target)) return;
        if (Boolean.getBoolean("sdlbackport.disabled") || System.getProperty("org.lwjgl.glfw.libname") != null)
            return;
        config = environment.getProperty(IEnvironment.Keys.GAMEDIR.get()).orElse(Paths.get("")).resolve("config");
        NativeBootstrap.prepare(true, config);
    }

    @Override public void initialize(IEnvironment env) {}

    @Override public void beginScanning(IEnvironment env) {
        // Every service is now initialized, including Forge's optional early window.
        if (config != null) EmberSettings.initializeFileOnly(config);
    }

    @Override public List<ITransformer> transformers() { return Collections.emptyList(); }
}
