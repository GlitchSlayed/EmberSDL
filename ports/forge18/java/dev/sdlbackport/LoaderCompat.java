package dev.sdlbackport;

import net.minecraftforge.fml.loading.FMLLoader;

public final class LoaderCompat {
    private LoaderCompat() {}
    public static boolean hasIxeris() {
        return FMLLoader.getLoadingModList().getModFileById("ixeris") != null;
    }
}
