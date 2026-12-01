package dev.sdlbackport;
public final class LoaderCompat {
    public static boolean hasIxeris() { return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("ixeris"); }
}
