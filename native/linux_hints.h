#ifndef EMBER_LINUX_HINTS_H
#define EMBER_LINUX_HINTS_H

// These hints must be available before video initialization. LWJGL dlopens
// the library directly, so there is no JNI_OnLoad callback to fetch settings.
// The bootstrap stages four bytes beside the privately extracted Linux .so.
#if defined(__linux__)
#include <dlfcn.h>
#include <stdbool.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

static inline bool ember_read_hints(const char *module, bool *wayland, bool *x11) {
    const char *slash = module ? strrchr(module, '/') : NULL;
    if (!slash) return false;
    const char filename[] = "ember-sdl.hints";
    size_t prefix = (size_t)(slash - module) + 1;
    char *path = malloc(prefix + sizeof(filename));
    if (!path) return false;
    memcpy(path, module, prefix);
    memcpy(path + prefix, filename, sizeof(filename));
    FILE *file = fopen(path, "rb");
    free(path);
    if (!file) return false;
    unsigned char bytes[4];
    bool valid = fread(bytes, 1, sizeof(bytes), file) == sizeof(bytes)
            && fgetc(file) == EOF && !ferror(file)
            && bytes[0] == 'E' && bytes[1] == '1' && bytes[2] <= 1 && bytes[3] <= 1;
    fclose(file);
    if (!valid) return false;
    *wayland = bytes[2] != 0;
    *x11 = bytes[3] != 0;
    return true;
}

static inline void ember_linux_hints(bool *wayland, bool *x11) {
    static const int anchor = 0;
    Dl_info info;
    if (dladdr(&anchor, &info)) ember_read_hints(info.dli_fname, wayland, x11);
}
#endif
#endif
