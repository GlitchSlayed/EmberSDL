package dev.sdlbackport;

import net.neoforged.fml.loading.FMLLoader;

public final class LoaderCompat {
    private LoaderCompat() {}
    public static boolean hasIxeris() {
        return FMLLoader.getCurrent().getLoadingModList().getModFileById("ixeris") != null;
    }
}
