#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include "../linux_hints.h"
#include <assert.h>
int main(void) {
    // Run only in a scratch directory (CTest uses the binary directory).
    bool wayland = true, x11 = true;
    assert(!ember_read_hints(NULL, &wayland, &x11));
    assert(!ember_read_hints("no-path", &wayland, &x11));
    for (int n = 0; n < 6; ++n) {
        unsigned char bytes[] = {'E','1',0,1,2};
        FILE *f = fopen("ember-sdl.hints", "wb");
        assert(f != NULL);
        size_t written = fwrite(bytes, 1, (size_t)n, f);
        fclose(f);
        assert(written == (size_t)n);
        wayland = true; x11 = false;
        bool valid = ember_read_hints("./libglfw_sdl.so", &wayland, &x11);
        assert(valid == (n == 4));
        assert(wayland != valid && x11 == valid);
    }
    remove("ember-sdl.hints");
    puts("PASS: Linux startup hints, truncation and extra-byte rejection");
    return 0;
}
