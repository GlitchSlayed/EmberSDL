package dev.sdlbackport;
public final class LoaderCompat {
    public static boolean hasIxeris() {
        var list = net.minecraftforge.fml.loading.LoadingModList.get();
        if (list != null && list.getMods().stream().anyMatch(mod -> mod.getModId().equals("ixeris"))) return true;
        // Resource lookup does not initialize Ixeris or its GLFW hooks.
        return LoaderCompat.class.getClassLoader().getResource("me/decce/ixeris/core/Ixeris.class") != null;
    }
}
