#!/bin/sh
set -eu
# Run inside a native BSD runner/VM with compiler, CMake, pkg-config and X11 dev packages.
platform="$(uname -s | tr '[:upper:]' '[:lower:]')-x86_64"
case "$(uname -m)" in amd64|x86_64) ;; *) echo "Unsupported BSD build architecture" >&2; exit 1;; esac
case "$platform" in freebsd-*|openbsd-*|netbsd-*) ;; *) exit 1;; esac
cmake -S native -B native/build -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_PREFIX_PATH='/usr/local;/usr/pkg;/usr/X11R6;/usr/X11R7' \
    -DSDL_X11=ON -DSDL_WAYLAND=OFF
cmake --build native/build --parallel 2
# Reject a silently headless SDL build.
grep -Eq '^#define SDL_VIDEO_DRIVER_X11 1' native/build/_deps/sdl3-build/include-config-release/build_config/SDL_build_config.h
mkdir -p "staging/$platform"
cp native/build/libglfw_sdl.so "staging/$platform/"
