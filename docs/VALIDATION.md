# 0.8.0-alpha.1 validation • 2026-12-19

**CI packages are available, not a game-tested release.** The
[Linux source workflow](https://github.com/GlitchSlayed/EmberSDL/actions/runs/50536082473)
passed six native suites and the offscreen LWJGL bridge on 3.2.2, 3.3.1, 3.3.3,
and 3.4.1. The [packaging workflow](https://github.com/GlitchSlayed/EmberSDL/actions/runs/50536082529)
built all ten targets with Gradle and all six desktop libraries then checked
the 60 native payloads, loader metadata, mappings and class levels. Neither
run launched Minecraft, validated graphics drivers or measured latency.
No GitHub or Modrinth release was published as part of these checks.

The table below records the initial source-only evidence, before those CI runs.

| Nodes | Evidence for this revision | Not yet verified |
|---|---|---|
| Forge + Fabric 1.16.5 | Client/server selection and settings against Java 8-level test doubles. Forge registers an early service only. | Actual ModLauncher 8 service order, splash and Fabric prelaunch, layouts, input. |
| Forge + Fabric 1.18.2 | Java 17-level test doubles; Forge locator, companion extraction and Fabric client startup. | Real loader discovery, callback/poll injection, renderer startup. |
| Forge + Fabric 1.20.1 | Original mapped source retained. Shared screen transaction fixture at language level 17. | Loom and Forge remap/refmap verification, game, native and renderer tests. |
| NeoForge + Fabric 1.21.1 | Original mapped source retained. Shared screen transaction fixture at language level 21. | FML 4/Mod Menu/Sodium integration, actual UI rendering, game and native tests. |
| NeoForge + Fabric 26.1.2 | FML 11 and Fabric entrypoint doubles, missing launch target and data/server checks. Java 21 syntax fixture only. | Java 25 compilation, real FML/loader APIs and containers, game and graphics tests. |

## Ran on Linux x86-64

- `python3 tools/check-offline.py` passed: ten-node source inventory, six desktop
  platform keys, loader template/resource checks, Java configuration rollback,
  extraction cleanup and hint staging, override and Ixeris guards, six loader
  control-flow fixtures and both mapped screen fixtures (320×240 widget bounds,
  conditional controls, Save/Cancel, reset and malformed-file protection).
- The artifact validator accepted six synthetic in-memory layouts assembled
  from the adapter fixture bytecode and templates, and rejected their missing
  bootstrap classes. No mocks or fixture payloads enter the submitted build.
- C11 tests compiled with `-Wall -Wextra -Werror` and passed for swap choice,
  adaptive and forced fallbacks, driver reporting, timing arithmetic, bounded
  mocked GL fence waits, unavailable Vulkan probes and Linux sidecar validation.
- Static checks found all 124 vendored GLFW function names and 15 expected
  platform accessor names. Compared with LWJGL generated sources: 114/114
  (3.2.2), 117/117 (3.3.1), 117/117 (3.3.3), 118/118 (3.4.1), plus the 15
  desktop names on 3.4.1. This is not a dynamic link or functional ABI test.
- A separate scancode probe using [SDL 3.2.28 numeric scancodes](https://github.com/libsdl-org/SDL/blob/release-3.2.28/include/SDL3/SDL_scancode.h)
  found 117 unique physical mappings, including the keypad, F1–F24 and menu.
- 19 synthetic renderer metadata combinations passed; the current upstream
  Celeritas target declarations parsed to the seven tracked overlaps. Stale,
  modified and changed-matrix source **fixtures** were rejected. No actual renderer
  was loaded, and the live Git source-check command still needs a networked clone.
- The two workflow YAML documents parsed; this does not execute Actions or Gradle.

The available Java 21 compiler module had no release symbol archive, so the
offline Java pass used `-source`/`-target`, not target-platform API verification.
Test doubles and synthetic files are created only inside temporary test trees.
They are not dependencies, native binaries or packaged releases.

## Initial local build blockers and next checks

The Gradle wrapper could not download Gradle 9.4.1 (`Network is unreachable`).
The full and ports-only attempts stopped before plugin resolution. There was no
usable SDL3/CMake desktop toolchain or JDK 25 in the test environment. The
Stonecutter graph, actual dependency resolution, compiler output, tests requiring
SDL, and native packaging are therefore **not verified**, even for the original
four variants.

On a networked build machine follow [the build instructions](../GITHUB_SETUP.md).
Then execute [the renderer gate](RENDERERS.md) and [hardware comparison](PRESENTATION.md)
for each target. Record regressions as unsupported until fixed. Do not infer
direct scanout or better latency from a successful build or CPU swap timing.

---
## Historical: 0.7.0-alpha validation (2026-12-01)

These results predate the native and Stonecutter changes. They do not validate 0.8.0.

Completed locally on Linux x86-64:

- Gradle 9.4.1 / JDK 21 builds of all four loader/version variants.
- Final JAR metadata, Java 17/21 class targets, common/loader isolation, logo and
  production mixin refmap checks. Forge's embedded companion is SRG-remapped;
  Fabric game references are intermediary-remapped.
- NeoForge bootstrap selection, dedicated-server skip, explicit overrides,
  service discovery and private native extraction checks.
- Sodium public configuration API binding/storage checks.
- Native latency-contract, GPU queue-limit and batched-input regression tests.
- 8,000-event Java/native batching bridge on LWJGL 3.3.1 and 3.3.3, on both
  Java 21 and Java 25. Java 25 emits upstream LWJGL native-access/Unsafe warnings.
- Packaged NeoForge native extraction, LWJGL binding resolution, offscreen GL
  rendering, GPU fence enable/disable and callback cleanup.
- Release inventory guard correctly refuses assembly without the other platforms.

Not validated: actual Minecraft launch with the new Forge/Fabric adapters,
Forge's default-provider module-layer handoff, dedicated-server launches, modpack
compatibility, real input-to-display latency, or Windows/macOS/ARM runtime.
The Forge provider delegates to an actual Forge DisplayWindow instance so the
module-read and loading-overlay handoffs remain owned by Forge. Another custom
early-window provider leaves SDL inactive rather than switching libraries late.

The shared native backend is unchanged by the multiloader split. Prior user
reports concern the earlier NeoForge/Linux build, not these new adapters.

## 0.7.1 Ixeris compatibility

Added loader-metadata detection and a Mixin plugin that leaves both Ember input
hooks unapplied with Ixeris present. Defensive direct-call guards also avoid
native batch registration/polling despite the JVM force-on property. The UI
preserves the saved preference while showing batching as disabled.

A game-layer startup redirect skips Ixeris's raw-input handler setup when SDL
is active; the normal call and original exception are preserved for GLFW. This
avoids attempting to mix into Ixeris core/config classes loaded before regular
mixin processing. The exact setup invocation was inspected in Ixeris 4.6.11
artifacts for Forge/Fabric 1.20.1 and NeoForge/Fabric 1.21.1.

Regression checks cover plugin policy, disabled UI bindings, preserved settings,
setup forwarding/suppression, and legacy callback delivery with both LWJGL
generations. These tests do not launch Minecraft or validate Windows input.
