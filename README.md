# Ember SDL — by GlitchSlayed

[![Source checks](https://github.com/GlitchSlayed/EmberSDL/actions/workflows/build.yml/badge.svg)](https://github.com/GlitchSlayed/EmberSDL/actions/workflows/build.yml)
[![Multiloader release JARs](https://github.com/GlitchSlayed/EmberSDL/actions/workflows/native.yml/badge.svg)](https://github.com/GlitchSlayed/EmberSDL/actions/workflows/native.yml)

<img src="common/src/main/resources/assets/sdlbackport/textures/gui/logo.png" width="150" height="150" alt="Ember SDL flame logo">

An experimental SDL3 window and input backend for Minecraft, with a GLFW
compatibility shim, Wayland-aware fullscreen selection, presentation controls
and optional batched input. Original implementation; not copied Mojang or BlazeSDL code.

## Variants

| Minecraft | Loader | Minimum loader | Java target | Settings UI |
| --- | --- | --- | --- | --- |
| 1.20.1 | Forge | 47.4.29 | 17 | Mods → Ember SDL → Config |
| 1.20.1 | Fabric | 0.18.4 | 17 | Mod Menu → Ember SDL |
| 1.21.1 | NeoForge | 21.1.268 | 21 | Mods → Config; Sodium Config API |
| 1.21.1 | Fabric | 0.18.4 | 21 | Mod Menu; Sodium Config API |

Install **one JAR matching your Minecraft version and loader**. Each release JAR
contains the same nine OS/CPU payloads; there are no separate Linux/Windows/macOS
downloads. There are four loader/version artifacts, not a single JAR spanning
incompatible loaders. The `common` artifact is a build module, not a mod to install.
No external SDL install, launcher library-path option or startup download is needed.
The supplied source ZIP contains no prebuilt universal native binaries.

Fabric does not need Fabric API. Mod Menu is optional; install it for a config
screen if Sodium's public config API is unavailable. The Sodium integration targets
its 0.8.13 public API on 1.21.1. Sodium 0.5 / Embeddium on 1.20.1 do not provide that
API; use the loader's config UI or `config/ember-sdl.properties` there.

Java 17 bytecode on 1.20.1 and Java 21 bytecode on 1.21.1 permit newer JVMs at the
mod-code level. This does not guarantee Java 25 support in every loader, Minecraft
version or modpack. Java 25 bridge tests pass with both LWJGL generations; the new four-variant
launch paths still require in-game testing.

## Source layout

- `common/src/main`: loader-independent native extraction, platform selection,
  settings and Java event batching; compiled against the older LWJGL 3.3.1 baseline.
- `common/src/client`: shared settings screen and input/poll mixins, compiled and
  remapped separately in each target.
- `versions/1.20.1` and `versions/1.21.1`: small Minecraft API adapters and version
  resources. Sodium's optional public API integration belongs to 1.21.1.
- `loaders/fabric`: Fabric prelaunch/client/Mod Menu adapters shared by both versions.
- `forge-1.20.1`, `fabric-1.20.1`, `neoforge-1.21.1`, `fabric-1.21.1`: loader metadata,
  dependencies, early bootstrap hooks and installable JAR builds.
- `native`: one shared C backend and native regression suite for every variant.

The build uses Fabric Loom and ModDevGradle (including its legacy Forge plugin),
with official Mojang mappings. No extra cross-loader runtime is bundled. Forge's
embedded game-layer companion is reobfuscated before nesting; Fabric JARs and
mixin refmaps are remapped to intermediary names. NeoForge uses Mojmap at runtime.

## Bootstrap

The bootstrap never references LWJGL or Minecraft classes before selecting the
native library. It preserves an explicit `org.lwjgl.glfw.libname` and honors
`-Dsdlbackport.disabled=true`. Missing platform payloads fail clearly.

NeoForge uses `GraphicsBootstrapper` before its early window. Forge uses a
SERVICE-layer `ImmediateWindowProvider` that retains the standard Forge early
window lifecycle and selects SDL first. This requires Forge 47.4.29; older Forge
builds are not supported. When the early window is disabled, its companion locator
performs selection before game loading. Replacing Forge's standard early-window
provider with another mod leaves SDL inactive rather than attempting an unsafe
late library switch. The log reports this conflict.

Both FML builds register an embedded normal mod companion, so Ember SDL appears
in the Mods menu while the bootstrap stays in the early service layer. Fabric
uses a client-only prelaunch entrypoint and normal client initializer. Dedicated
servers and data generation do not activate graphics.

## Build and release

Use a full **JDK 21** to run Gradle. Compilation targets Java 17 or 21 as listed
above. The Gradle wrapper is included; dependencies download during the build.

```sh
./gradlew build
python3 tools/verify-artifacts.py
# A single target, for example:
./gradlew :fabric-1.20.1:build
```

The installable artifacts are in each loader module's `build/libs`. Local builds
carry `-local` and include only whatever is staged in `native/dist`; they may lack
natives entirely. They are not complete releases. Sources JARs are not installable.

For desktop native builds, install CMake, a C compiler and the OS development
headers, then build and stage each platform's library:

```sh
cmake -S native -B native/build-desktop -DCMAKE_BUILD_TYPE=Release
cmake --build native/build-desktop --parallel 4
# Copy to native/dist/<platform>/<library>, as listed in native/platforms.properties.
./gradlew -PnativeRelease check assembleRelease
```

Release assembly requires Linux/Windows/macOS x86-64 and ARM64, plus
FreeBSD/OpenBSD/NetBSD x86-64. SDL 3.2.28 is statically linked from a pinned commit.
Never stage an offscreen-only test library as a desktop payload. BSD launchers
still need BSD builds of the game's other LWJGL libraries; Ember supplies only
the window/input backend. See [GITHUB_SETUP.md](GITHUB_SETUP.md) for the full
source import and CI release workflow.

## Ixeris compatibility

Ixeris is detected from loader metadata before Ember's input mixins apply. When
installed, Ember leaves its callback-registration and polling mixins unapplied,
so Ixeris retains control of event threading, callback dispatch, state caching
and its FPS limiter. Ember continues providing the SDL backend and presentation
controls. This is a compatibility fallback, not combined Ember/Ixeris batching.

The batch control shows **Off (Ixeris)** / a disabled Sodium option. Your saved
`batchedInput` preference is retained and becomes usable after removing Ixeris.
`-DemberSDL.batchInput=true` cannot bypass this guard. Detection is conservative:
an installed Ixeris also blocks Ember batching when Ixeris is disabled in its
own config or unsupported on the current platform.

With SDL active, a startup hook skips creating Ixeris's separate Windows buffered
raw-input handler. Ixeris then polls through GLFW into SDL on its event thread.
Its config file is not changed. With Ember disabled or another GLFW library
selected, the original Ixeris input setup is forwarded normally.

The startup injection target was checked in all four **Ixeris 4.6.11** release
variants, including NeoForge's nested mod JAR. Other versions need verification.
Tests cover hook selection, override bypass prevention, preference retention,
legacy callback delivery and raw-input setup suppression/forwarding. Actual
Minecraft launches with this integration, especially Windows, remain untested.
Look for `Ixeris compatibility active` in the log; if buffered setup is requested
while SDL is active, it also logs `Ixeris buffered input bypassed`.

## Controls and latency

Settings are shared across all variants and saved to `config/ember-sdl.properties`:
fullscreen display, adaptive VSync, experimental GPU queue limit and experimental
batched input. All experimental controls default off. Cancel discards UI edits.

Wayland uses SDL's double-buffer hint at lowest priority to submit before waiting
for the compositor callback. Explicit SDL environment settings still win; no
Wayland/X11 driver is forced. Adaptive VSync falls back to normal VSync when
unsupported. The optional GL-fence limiter can lower FPS and is not a VRR guarantee.

Batched input pumps SDL once per pass and drains up to 256 records per chunk.
It never waits for a chunk to fill. Owned key/mouse callbacks dispatch directly
in Java; per-record native lifetime/ownership/cursor checks remain. Text, focus,
resize and drop events retain ordered native compatibility dispatch. A replaced
callback falls back to the normal GLFW path. Motion is not coalesced or dropped.

A pass is bounded to 16,384 events; overflow stays queued for the next poll.
Input arriving after the pump may also wait for the next poll. This is less queue
API overhead, **not a measured input-to-display latency improvement**. Direct,
reentrant GLFW polling by other mods and competing mixin redirects need in-game
validation. The optional hooks can remain inactive under conflicts; look for
`Batched input polling active` in the log, not just the enabled toggle.

## Checks and remaining validation

`tools/verify-artifacts.py` checks loader metadata, companion isolation, JVM class
versions, icons and production mixin refmaps in all four final artifacts. Java
checks cover bootstrap selection/extraction/overrides and Sodium config bindings.
The native regression suite covers input ordering, cursor state, callback changes,
window destruction, bounded floods, context isolation and queue-limit behavior.

```sh
cmake -S native -B native/build -DSDL_BACKPORT_TESTS=ON
cmake --build native/build --parallel 4
ctest --test-dir native/build --output-on-failure
python3 native/tests/batch_java_smoke.py native/build/libglfw_sdl.so
```

These checks are not a real Minecraft launch. New loader/version combinations,
Windows/macOS/ARM/BSD, mixed DPI, monitor changes and third-party early-window mods
still need integration testing. Only Linux x86-64 natives were built locally.
Some GLFW functionality remains incomplete: joystick/gamepads, monitor hotplug,
keypad/extended keys, IME composition, gamma, hints/attributes and native-handle
parity. Do not infer full compatibility from successful symbol loading.

Original code is MIT licensed. GLFW's header and SDL retain their zlib licenses.
See `TEMPLATE_LICENSE.txt` for the original NeoForge MDK attribution, and
[backend history](docs/backend-history.md) for earlier implementation notes;
its old single-loader build paths are historical.
