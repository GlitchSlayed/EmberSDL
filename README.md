# EmberSDL

<img src="common/src/main/resources/assets/sdlbackport/textures/gui/logo.png" width="120" height="120" alt="Ember SDL flame logo">

An experimental **OpenGL** window, input and presentation backend for Minecraft clients.
Ember implements the GLFW entry points used by LWJGL over a shared SDL3 native library.
It does not replace the renderer, change Minecraft's FPS cap or require a graphics mod.

**0.8.0-alpha.1 is experimental.** The original four builds and six new adapters
share one Stonecutter graph. CI builds and verifies their packages, but has not
tested live Minecraft clients or in-game latency. See [validation](docs/VALIDATION.md).

## Choose one client

| Minecraft | Loader target(s) | Java bytecode | Configuration |
|---|---|---:|---|
| 1.16.5 | Forge 36.2.42 / Fabric 0.18.4 | 8 | File; Forge is an early service only |
| 1.18.2 | Forge 40.3.12 / Fabric 0.18.4 | 17 | File |
| 1.20.1 | Forge 47.4.29 / Fabric 0.18.4 | 17 | Mods → Config / optional Mod Menu, or file |
| 1.21.1 | NeoForge 21.1.268 / Fabric 0.18.4 | 21 | Same, plus optional Sodium API page |
| 26.1.2 | NeoForge 26.1.2.130 / Fabric 0.20.1 | 25 | File |

These are target pins, not verified minimums. A Java target describes the mod code;
the game, renderer, other mods and loader can have tighter requirements.
The six additional targets use the same SDL presentation engine but not the mapped
Minecraft GUI. Forge 1.16.5 has no mod-list entry or batching mixin.

Each complete release artifact is for **one game/loader pair** and includes
Linux, Windows and macOS on x86-64 and ARM64. The game still needs its other
LWJGL libraries, a suitable driver and a matching JVM architecture. Install only
the corresponding JAR in a disposable client profile's `mods` directory. Do not
install `common`, the embedded companion, a sources JAR or an unstaged local build.

## Build with Stonecutter

Install Git and **JDK 21** to run Gradle. Install **JDK 25** as well for
Minecraft **26.1.2** or the full matrix. Gradle detects installed JDKs; if it
misses Java 25, point `JAVA_HOME_25_X64` to that JDK on x86-64, or set
`org.gradle.java.installations.paths` for your architecture.

```sh
git clone https://github.com/GlitchSlayed/EmberSDL.git
cd EmberSDL
./gradlew projects                   # list the Stonecutter targets
./gradlew :fabric-1.21.1:build         # build one loader + Minecraft version
./gradlew build                       # build all ten targets
```

Use `gradlew.bat` on Windows. Replace `fabric-1.21.1` with a name from
`./gradlew projects` or [the target list](gradle/targets.properties). To build
one of the six lightweight adapters without configuring the four mapped targets,
use `./gradlew -Pember.portsOnly=true :fabric-26.1.2:build`.

JARs land in `<target>/build/libs/`. A plain build produces `-local.jar` files
and does not compile SDL. **To test one locally, first bundle a matching native
library.** For example, on Linux x86-64 with CMake 3.22+, a C compiler and the
[X11/Wayland/OpenGL development packages](GITHUB_SETUP.md):

```sh
cmake -S native -B native/build-desktop -DCMAKE_BUILD_TYPE=Release
cmake --build native/build-desktop --parallel
mkdir -p native/build-desktop/staged/linux-x86_64
cp native/build-desktop/libglfw_sdl.so native/build-desktop/staged/linux-x86_64/
./gradlew -Pember.localPlatform=linux-x86_64 :fabric-1.21.1:build
```

A CI release JAR instead bundles all six native targets for its game/loader
pair. For the native filenames, other platforms, and release packaging, see
[the build guide](GITHUB_SETUP.md). Use a fresh test profile.

## Configure and recover

- `config/ember-sdl.properties` is shared by all adapters. Start with `swapMode=game`
  and the queue limiter off. The [presentation guide](docs/PRESENTATION.md) has all
  nine options, fast vs tear-free experiments, driver fallbacks and an A/B procedure.
- In the four mapped builds, open Ember's settings to change live controls and
  inspect the previous swap request, SDL's reported interval and the active display
  driver. The two Linux startup hints take effect after restart. On Sodium 0.8.13
  for 1.21.1, use the external settings page for all options.
- Ember preserves an explicit `org.lwjgl.glfw.libname`. Add `-Dsdlbackport.disabled=true`
  to skip native selection, or remove the JAR to remove all hooks. Do not swap
  native libraries mid-process. A missing payload fails clearly rather than
  silently claiming SDL is active.
- Optional renderers: [Sodium, Embeddium and current upstream Celeritas](docs/RENDERERS.md).
  The test matrix tracks candidate pairs, not game compatibility certifications.
- If Ixeris is detected, Ember declines callback and polling hooks, even with a
  forced batching JVM property. The original four also retain the Windows buffered
  handler guard for Ixeris 4.6.11. Do not assume that extra guard on new adapters.

## Source map

- `settings.gradle.kts` / `stonecutter.gradle.kts` / `gradle/targets.properties`:
  version graph and build selection. [Port notes](docs/PORTS.md) explain why the
  early service contracts differ and which units are shared.
- `common/src/main`: Java 8-compatible extraction, configuration, JNI and input batching.
  `common/src/mixin`: optional input ownership policy. `common/src/client`:
  the original mapped Minecraft options screen and injection adapters.
- `ports`: the new loader entry points, service files, narrow optional LWJGL
  call-site redirects and metadata templates. `versions`, `loaders` and the original
  four module folders retain the game-specific UI, mappings and bootstrap adapters.
- `native`: one C backend, swap negotiation, bounded GPU fence waits, physical key
  mapping, Linux startup hints and an Apple-only Objective-C content-view accessor.

This is not full GLFW parity. The backend does not expose joysticks, Vulkan
presentation, gamma ramps, complete monitor hotplug or all IME/native-handle APIs.
Matching symbol names is not a proof of behavior. The project's original code is
MIT licensed; GLFW and SDL retain their zlib licenses. See `TEMPLATE_LICENSE.txt`
for the original MDK attribution and [history](docs/backend-history.md) for earlier work.
