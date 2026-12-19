package dev.sdlbackport.bootstrap;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper;

/** FML 11 no longer requires the old --launchTarget argument. */
public final class Neo26Bootstrap implements GraphicsBootstrapper {
    @Override public String name() { return "Ember SDL"; }

    static boolean isGameClient(String[] args) {
        if (FMLLoader.getCurrent().getDist() != Dist.CLIENT) return false;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if ("--output".equals(arg) || arg.startsWith("--output=") || "--reports".equals(arg)
                    || "--all".equals(arg) || "--validate".equals(arg) || "--datagen".equals(arg))
                return false;
            if (arg.startsWith("--launchTarget=") || "--launchTarget".equals(arg)) {
                String target = arg.startsWith("--launchTarget=") ? arg.substring(15)
                        : i + 1 < args.length ? args[i + 1] : "";
                if (!NativeBootstrap.isForgeClient(target) && !"neoforgeclient".equals(target)
                        && !"neoforgeclientdev".equals(target) && !"neoforgeclientuserdev".equals(target))
                    return false;
            }
        }
        return true;
    }

    @Override public void bootstrap(String[] args) {
        if (isGameClient(args)) NativeBootstrap.prepare(true, FMLPaths.CONFIGDIR.get());
    }
}
