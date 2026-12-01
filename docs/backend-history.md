> Historical notes from the original NeoForge-only build. Use the root README for current build paths and loader support.

# Ember SDL — by GlitchSlayed

<img src="../common/src/main/resources/assets/sdlbackport/textures/gui/logo.png" width="150" height="150" alt="Ember SDL flame logo">

Experimental NeoForge 1.21.1 drop-in SDL backend.

**Source archive setup:** start with [GITHUB_SETUP.md](GITHUB_SETUP.md) to import
this project and build the single unified JAR in GitHub Actions.

## Install

Targets NeoForge **21.1.268 / FML 4.0.45** on Java 21. Older loader versions
without the graphics bootstrap SPI are not supported.

Put the platform-specific **bundled native JAR** or the complete universal release
JAR into the client's `mods` directory. No JVM library path, external SDL install,
or splash-screen configuration is required. Remove any old companion JAR first.
Remove the JAR to uninstall. Keep only one SDL Backport JAR installed.

The local `*-linux-x86_64.jar` is experimental and built on Debian 13 (glibc 2.41);
it is not suitable for older glibc distributions. It includes X11 and Wayland
support. The nine-target unified release must be built by the supplied CI;
Windows/macOS/ARM binaries have not been produced or validated in this workspace.
Do not install `*-bootstrap-dev.jar`: it is a development build and may have no
native binaries. A bundled library is not evidence of complete GLFW compatibility.

NeoForge discovers our `GraphicsBootstrapper` in its SERVICE layer, before its
early window initializes GLFW. The bootstrap picks the OS/CPU resource, extracts
it into a private temporary directory and sets LWJGL's library name internally.
The outer early service is excluded from normal mod discovery. Its candidate
locator registers a bundled companion JAR as a normal mod, so **SDL Backport**
appears as **Ember SDL** in the Mods menu with **GlitchSlayed** as author. Only the companion
runs the ordinary `@Mod` entrypoint; the bootstrap stays in the SERVICE layer. Servers and data generators are skipped.
An explicitly configured `org.lwjgl.glfw.libname` is preserved. The optional
`-Dsdlbackport.disabled=true` switch bypasses activation for troubleshooting.
Missing platform binaries fail clearly before GLFW initialization, rather than
silently pretending SDL is active. A temporary directory on a `noexec` mount may
require an executable `java.io.tmpdir`. Temporary files are scheduled for cleanup;
Windows may retain a locked DLL until manual/temp-directory cleanup after exit.

## Build

Use a full Java 21 JDK, CMake 3.22+, a C compiler, Git and SDL desktop development
dependencies. The native CMake build fetches SDL 3.2.28 at a pinned commit.

```sh
cmake -S native -B native/build -DCMAKE_BUILD_TYPE=Release
cmake --build native/build --parallel
# Stage each platform binary under native/dist/<platform>/, then:
./gradlew -PnativeRelease assembleRelease
```

The unified release requires Linux/Windows/macOS on x86_64 and ARM64, plus
FreeBSD/OpenBSD/NetBSD on x86_64, before packaging. `.github/workflows/native.yml` builds each on a
native runner and assembles one JAR. For a local platform-only artifact, stage
its binary and run `./gradlew -PnativePlatform=linux-x86_64 build`. Default
`./gradlew build` emits a bootstrap-dev artifact. Never stage an offscreen-only
library into a desktop release. Standard OS graphics drivers are still required.
SDL is linked statically; the JAR includes its license. No download happens at
Minecraft startup. This is an original GLFW compatibility implementation, not
Mojang source or a source backport of BlazeSDL.

## Implemented

SDL video lifecycle, OpenGL context creation/proc lookup/swap, window dimensions
and framebuffer dimensions, basic window hints, focus/resize/close callbacks,
physical key translation, Unicode text events, mouse buttons, wheel and relative
mouse motion, clipboard, display enumeration/video modes, fullscreen, icons,
and timing. Keyboard mapping currently covers letters, digits, F1–F12,
modifiers, navigation and punctuation.

## Remaining work before a usable release

All core symbols required by LWJGL 3.3.3 are exported, but their behavior is
not fully implemented. Keypad/extended keys, monitor hotplug callbacks, window
attribute/hint parity, native OS handle APIs, joystick/gamepad support, gamma ramps, custom allocators, complete
error reporting, text composition and accessibility behavior need work.
Multi-monitor fullscreen, mixed DPI, thread ownership, focus transitions and
NeoForge early-display context sharing need integration validation. Raw motion
is currently SDL relative motion; the independent GLFW raw-mode toggle is not
implemented. The bootstrap handles native installation; the backend itself remains experimental.

## Validation

`python native/tests/smoke.py` exercises the compiled Linux library with SDL's
offscreen driver: initialization, OpenGL window/context creation, GL function
lookup, dimensions, event pump, buffer swap and destruction. This passed in the
workspace. `native/tests/lwjgl_smoke.py` additionally passed LWJGL 3.3.3 loading,
OpenGL capability creation/rendering and callback cleanup with a full JDK 21.
These checks do not establish Minecraft, desktop or third-party mod
compatibility. The NeoForge companion passed `./gradlew build` with a full Java 21 JDK.
The supplied Linux native remains experimental, not production validated.

Original code is MIT licensed. `native/glfw3.h` retains GLFW's embedded zlib
license. SDL is under the zlib license in its fetched source. The Gradle project
was initialized from NeoForgeMDKs/MDK-1.21.1-ModDevGradle; see TEMPLATE_LICENSE.txt.

## Input latency and presentation changes

The backend now defaults `SDL_VIDEO_DOUBLE_BUFFER=1` at SDL's lowest hint
priority. In SDL 3.2.28's Wayland EGL backend this submits the finished frame
before waiting for the compositor frame callback, instead of waiting before
submission. This can reduce presentation delay; the compositor and GPU driver
still determine scanout and buffering. It is not a measured latency guarantee.
Set the environment variable `SDL_VIDEO_DOUBLE_BUFFER=0` before launching to
restore SDL's original scheduling. Other desktop backends ignore this hint.
The backend does not force Wayland or X11; SDL retains platform selection and
its available backend fallbacks. Explicit `SDL_VIDEO_DRIVER` settings are honored.

Minecraft's swap interval is preserved by default. For optional adaptive VSync,
set `SDL_BACKPORT_ADAPTIVE_VSYNC=1` in the launcher's environment. A request for
interval 1 then attempts -1, falling back to 1 if unsupported (including SDL's
Wayland backend). Interval 0 stays 0. Adaptive VSync may tear when late and is
not a VRR guarantee. Disabling Minecraft VSync may improve responsiveness but
can increase tearing, GPU usage and driver queueing. There is no extra frame
limiter, `glFinish`, busy-wait, or callback dispatch inside buffer swaps.

Input uses a precomputed reverse key map and direct SDL-window property lookup.
Events are delivered in order without coalescing, dropping relative deltas, or
changing callback frequency. This avoids changing mouse sensitivity/smoothing
semantics in Minecraft and other mods. Current OpenGL context bookkeeping is
thread-local; creating a window restores the previous native context. Context
profile, forward compatibility, debug, sRGB and multisample hints are forwarded
to SDL. sRGB/MSAA remain opt-in; capability requests may fail on unsupported
hardware rather than silently changing rendering quality.

Run the added regression tests with:

```sh
cmake -S native -B native/build -DSDL_BACKPORT_TESTS=ON
cmake --build native/build --parallel
ctest --test-dir native/build --output-on-failure
```

They use SDL's offscreen driver and check 8,000 relative motion events with an
interleaved button event, context restoration/thread isolation, hint override,
key-map bounds, and mocked adaptive-swap fallback/failure behavior. Reported
CPU burst time is **not** input-to-photon latency. The existing native and LWJGL
smoke tests also pass on Linux offscreen. A CI workflow is supplied to compile
Linux (X11/Wayland), Windows and macOS libraries; it has not been run here.

Full OS/GLFW compatibility is still a release blocker, not an achieved claim.
Test actual Minecraft on native Wayland, X11, Windows and macOS, including
fractional DPI, fullscreen transitions, shared early-display contexts, focus,
IME, clipboard and third-party mods. Compare VSync-on/off frame-time percentiles
and high-speed-camera input-to-photon measurements on each compositor/GPU.
This iteration does not remove the prototype limitations listed above.


## Drop-in packaging checks

`./gradlew bootstrapTest` checks client/server detection, supported OS/CPU names,
explicit overrides, service discovery, extraction integrity and separate paths
for concurrent instances. `native/tests/drop_in_smoke.py <bundled-jar>` loads the
service from the actual JAR, extracts the native and renders via LWJGL with no
`org.lwjgl.glfw.libname` argument. This passed for the local Linux desktop build
using SDL's offscreen driver. It tests the service/JAR/native integration, not a
complete NeoForge/Minecraft launch. The release gate was also checked to reject
missing non-Linux platform libraries. The universal CI has not been executed.

## Java 25 runtime verification

On 2026-12-01 the existing Linux x86-64 bundled JAR was tested, unchanged, on
Temurin 25.0.5.1+2. Its bootstrap class is Java 21 bytecode (major version 65).
Bootstrap selection/server-skip/override/extraction tests passed. The packaged
JAR service-discovery and LWJGL rendering smoke test also passed, using SDL's
offscreen driver and no native-library override JVM argument.

This verifies that path on Java 25; it does not certify full NeoForge startup,
gameplay, other mods or other operating systems. LWJGL 3.3.3 emitted an
"Unsupported JNI version detected, this may result in a crash" warning, plus
native-access and deprecated Unsafe warnings. These are upstream runtime
compatibility concerns, not resolved by targeting Java 21 bytecode. Java 21
remains the conservative runtime recommendation until the complete game stack
is validated on Java 25. No Java 25-specific flags were required for these tests.


## Verify activation (0.2.0-alpha and later)

Replace the old SDL Backport JAR; do not install both versions. The Mods menu
should list **Ember SDL**, author **GlitchSlayed**. In `logs/latest.log`, search
for `SDL Backport ACTIVE` or `SDL Backport INACTIVE`. These messages come from
checking the actual loaded native backend via `glfwGetVersionString`, not merely
finding the JAR. `Selected bundled SDL backend` is an earlier selection message;
it alone does not prove the library initialized successfully. An INACTIVE
message can result from the disable switch or an explicit GLFW library override.

The nested companion's extraction, discovery-pipeline registration, authorship
metadata and separation from bootstrap classes have an integration smoke test
in `native/tests/CompanionSmoke.java`. The actual in-game menu has not been
visually verified here.


## 0.3.0 — Ember SDL

The display name is now **Ember SDL**, with filenames such as
`EmberSDL-1.21.1-0.3.0-alpha-linux-x86_64.jar`. The mod ID remains `sdlbackport`.
Replace the previous JAR, rather than installing both. Author: **GlitchSlayed**.

Open **Mods → Ember SDL → Config** for live SDL status, platform driver and
framebuffer dimensions. Fullscreen policy and adaptive VSync settings are saved
to `config/ember-sdl.properties`. Save applies VSync immediately; monitor policy
applies on the next fullscreen entry. Cancel discards edits. These settings load
after the early splash screen, before gameplay. Explicit config values take
precedence over the adaptive-VSync environment hint once the companion loads.

Fullscreen policy:

- **Auto:** use SDL's current display on Wayland; honor Minecraft elsewhere.
- **Current display:** fullscreen on the display SDL associates with the window.
- **Primary display:** prefer SDL's primary display (compositor designation).
- **Minecraft choice:** preserve Minecraft's requested display.

On Wayland, the backend no longer guesses a fullscreen destination using global
window coordinates. It targets an SDL display mode directly, and avoids leaving
and re-entering fullscreen unnecessarily. GNOME/compositor behavior still needs
user validation; this is not a promise that every compositor honors every request.
For the reported small-window/F11 issue, try Auto first, then Primary display.

Compatibility additions include resizable/decorated/maximized/floating/hovered
window attributes; borrowed native Win32/Cocoa/X11/Wayland window handles;
X11/Wayland connection handles; and SDL primary-selection clipboard forwarding.
LWJGL's eagerly resolved native-platform function tables now initialize. Native
monitor IDs and attaching foreign Win32 windows explicitly remain unsupported.
No input coalescing, sensitivity or focus behavior was changed in this release.

Validation: Java build and companion packaging checks; native fullscreen policy
and input-order regressions; packaged JNI configuration calls; native-platform
function table loading; offscreen OpenGL rendering. Java 25 smoke testing still
emits the previously documented upstream LWJGL warnings. Config-screen rendering
and the GNOME multi-monitor fix have not been visually verified here.

## 0.4.0 — optional GPU queue limit and redundant-event filtering

In **Mods → Ember SDL → Config**, enable **GPU queue limit: 1 frame
(experimental)** and Save. It defaults to **Off**, including when upgrading an
existing configuration. The setting is persisted as `gpuQueueLimit` in
`config/ember-sdl.properties` and applies without restarting.

When enabled, the current context inserts an OpenGL fence immediately before
swap and waits after swap for that frame's rendering to complete. This prevents
CPU submission of the next frame through this swap loop until the fence signals.
It can reduce render-ahead at the cost of CPU/GPU overlap and FPS. It does not
limit the compositor's buffers, other contexts or display scanout, and does not
guarantee a latency improvement. VSync and fullscreen settings remain independent.
There is no glFinish or event pumping during the wait. Waits use blocking 1 ms
slices, with at most 50 attempts; driver scheduling may exceed that nominal budget.

Unavailable fence entrypoints, fence creation failure, wait failure or timeout
turn off limiting for that context, log a warning, and retain normal presentation.
The Config screen shows the fallback when the affected rendering context is
current. Restart to retry a context that has fallen back. Every created fence is
deleted, including swap-error and timeout paths. With the option Off there are
no fence calls; the native toggle is atomic for startup/render-thread handoff.

Resize/DPI filtering is always enabled. It remembers the last delivered logical
size, framebuffer size and content scale independently and skips only unchanged
values. It keeps actual A → B → A transitions and callback order, and resets the
appropriate cache on callback registration/replacement. The first event remains
deliverable. Input callbacks and fullscreen display policy are unchanged.

Validation: native regression tests cover duplicate sizes/scales, independent
channels, transition order and callback replacement. Mock fence tests cover
completion, bounded timeout, wait failure and deletion. The bundled JAR passed
actual offscreen OpenGL fence enable/render/disable tests and companion packaging
checks on Java 21, plus the fence/render test on Java 25 (with the existing
upstream LWJGL warnings). No desktop input-to-photon benchmark or in-game Config
screen visual check was performed here.

## 0.5.0 — Sodium Config API

With Sodium **0.8.13 for NeoForge 1.21.1**, open **Options → Video Settings →
Ember SDL → Window & Presentation**. The page provides native Sodium controls
for fullscreen display policy, adaptive VSync, and the experimental GPU queue
limiter. Tooltips explain timing, fallbacks and performance tradeoffs. A second
**Backend Status & Fallback Settings** page opens Ember's existing status screen.

Integration uses Sodium's public `ConfigEntryPoint` metadata API and a compile-only
API dependency, without mixins or bundled Sodium classes. The metadata resides
in the normal GAME-layer companion, not the early SERVICE-layer bootstrap.
Sodium remains optional. Builds without this API retain **Mods → Ember SDL →
Config**; older Sodium versions are not claimed to expose the new page.

Sodium handles pending edits, Apply and Cancel. Bindings stage changed fields;
a shared storage handler saves them together to the same
`config/ember-sdl.properties` file and applies native settings. A failed save
restores the previous in-memory values, logs the failure and opens the fallback
screen with an error message. Defaults and native capability gating are unchanged;
the GPU limiter stays Off by default. No renderer reload is requested.

Validation: compiled against the published 0.8.13+mc1.21.1 API; registration tests
with API-interface proxies check pages, controls, bindings, defaults, capability
gating and the shared storage handler. Packaged-JAR checks confirm metadata,
translations and optional-dependency isolation. The native smoke test passes
without Sodium on its classpath, including Java 25 with the already documented
LWJGL warnings. Actual Sodium UI rendering and Apply/Cancel interaction still
need an in-game check.


## Unified distribution target

The intended release is **one `EmberSDL-1.21.1-<version>.jar`**, containing all
libraries listed in `native/platforms.properties`. It chooses the native library
automatically. End users do not choose an OS-specific Ember JAR or install SDL.

The workflow builds six Linux/Windows/macOS targets and three native BSD VM
targets, then merges their artifacts into that single JAR. Release packaging
rejects missing or tiny payloads. A final CI check validates binary format and
CPU architecture. BSD ARM64 and other unlisted architectures are not packaged.
BSD support also requires a Minecraft launcher with working BSD-native LWJGL
and other game dependencies: bundling SDL does not supply those upstream natives.
X11 is the configured BSD display backend; BSD Wayland is not enabled by this
workflow. These build paths have not yet run or been runtime validated.

**Current availability:** only Linux x86-64 has been built locally. No completed
unified JAR exists yet. The other eight native jobs must finish on their target
runners. Do not rename a Linux artifact to make it look universal. To build in a
project repository, run the **Drop-in release JAR** workflow and download its
**EmberSDL-unified** artifact after all jobs pass. Local assembly after collecting
all native libraries is `./gradlew -PnativeRelease check assembleRelease`.


The flame logo supplied by GlitchSlayed is included in the Mods menu and Sodium
settings header in its original colors. Its black background is preserved.

## 0.6.0 — experimental batched input

Enable **Batched input (experimental)** in Sodium's Ember SDL page or the
Mods-menu Config screen. It defaults Off and persists as `batchedInput` in
`config/ember-sdl.properties`. The diagnostic JVM override
`-DemberSDL.batchInput=true` is also available (remove it to use the UI setting).

Client-only mixins wrap Minecraft's InputConstants callback registration and
RenderSystem polling. Managed key, cursor, button and wheel events drain through
a reusable direct buffer in chunks of at most 256 records. Their Java callback
objects are invoked directly, avoiding the LWJGL native-to-Java callback
trampoline for those events. This is **not zero-JNI polling**: there is a downcall
per chunk and a downcall per record for window lifetime, callback ownership and
cursor-state checks. No latency or CPU improvement has been measured yet.

A mod replacing a callback revokes batch ownership. Its events use normal native
callback dispatch. Text/Unicode, window/focus, file-drop and other events form
compatibility boundaries: earlier managed events drain before the boundary is
dispatched. Cursor state is committed per delivered event; all motion deltas and
A→B transitions are preserved. The chunk buffer does not drop overflow events.
Destroyed windows are checked before delivery. Wait-based polling and direct
GLFW polls outside the RenderSystem hook retain the legacy path, including JNI
upcalls. Highly reentrant mods invoking GLFW polling directly inside callbacks
have not been validated; leave batching Off if they exhibit ordering issues.

The injection points are optional, so conflicting redirects can leave individual
hooks inactive rather than making this feature mandatory. An actual use of the
batch poll hook logs `Batched input polling active`; the UI toggle alone does not
prove another mod allowed the hook to apply. Full Minecraft/Mixin application and
modpack compatibility still need in-game testing.

Tests cover an 8,000-event burst with no managed native callback invocations,
ordered compatibility boundaries, cursor queries, callback replacement and
window destruction. `batch_java_smoke.py` exercises the real JNI buffer and Java
callback bridge with 8,000 ordered events, without launching Minecraft. The
existing resize, GPU-fence, bootstrap and Sodium API tests still pass. Source
checks CI now runs the native and Java batching smoke tests. The native text
path also delivers the deprecated char-mods callback used by 1.21.1 keyboard
setup, alongside the plain character callback.

## Bulk event queue reads

Experimental batching now pumps SDL once per polling pass and reads queued events
in chunks of up to 256 using SDL_PeepEvents. It never waits for a chunk to fill.
Compatibility events stay in SDL's queue until preceding managed events have
been delivered. All event consumers must use SDL's event thread. Per-record
Java-to-native safety checks remain.

A pass processes at most 16,384 events to bound input-flood work; remaining
events stay queued for the next poll. This can delay delivery during floods.
OS input arriving after the pump may also await the next poll. Fewer queue API
calls are not proof of lower input-to-display latency; in-game measurements
are still needed. Batching remains off by default.

Native regression tests additionally check one pump and no SDL_PollEvent calls
for the batched burst, Unicode ordering across batch boundaries, and delivery
of a 20,000-event flood across bounded passes without dropping motion events.
