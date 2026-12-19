# Stonecutter and loader boundaries

## What is shared

[Stonecutter 0.9.7](https://plugins.gradle.org/plugin/dev.kikugie.stonecutter/0.9.7)
owns the root version graph. `settings.gradle.kts` turns each entry in
`gradle/targets.properties` into a named project with a semantic Minecraft version
and an assigned Kotlin build script. The controller is `stonecutter.gradle.kts`.
Generated `versions/<loader>-<game>` workdirs are not hand-maintained sources.
The existing `versions/1.20.1` and `versions/1.21.1` are hand-written API adapters.
The build uses Stonecutter for project selection and orchestration, **not** a
second runtime or large conditionally commented Java source files.

The target table is also read by Python artifact validation. The four mapped
nodes keep independent Loom, ModDevGradle and legacy ModDevGradle mapping
pipelines. The six new nodes share `gradle/bridge.gradle`. That script uses the
Java plugin with pinned compile-only launcher, LWJGL and (where required) Mixin
APIs. Their code contains no linked Minecraft game classes and no bundled
loader, renderer, Mixin or LWJGL implementation. This avoids applying modern
mapping tools to Forge 36 and avoids remapping already unobfuscated 26.1.2.
The current source uses the same [named-version convention as this multi-loader
Stonecutter build](https://github.com/TeamMidnightDust/MidnightLib/blob/multiversion/settings.gradle.kts).

`NativeBootstrap` does not touch LWJGL until the loader has selected the native
library. Bundled extraction uses a bounded buffer and a read-back SHA-256 check
in a private temporary directory. The check detects a bad copy, not a malicious
source. Explicit native-library selection and the disable flag win. On Linux,
two optional hint bytes are available before SDL video initialization; no
environment variables or global game options are edited.

## What has to remain separate

| Nodes | Selection point | Game layer |
|---|---|---|
| `forge-1.16.5` | ModLauncher 8 transformation service; `argumentValues` checks the client launch target before FML's optional GL splash. | No transformations. File controls initialized in `beginScanning`. No companion, GUI, or input redirects. |
| `fabric-1.16.5`, `fabric-1.18.2`, `fabric-26.1.2` | Client-only Fabric prelaunch entrypoint. | File initializer and shared optional callbacks/polling redirects. No Fabric API or Mod Menu required. |
| `forge-1.18.2` | Forge 40 discovery locator, after its no-visualization startup step. | Service-layer shell extracts a game-layer companion with client metadata, entrypoint and mixins. |
| `forge-1.20.1` | Existing delegated default early window; if disabled, the locator selects the backend instead. A competing early provider keeps its original library. | Reobfuscated nested companion with Forge settings page and production mixin refmap. |
| `fabric-1.20.1`, `fabric-1.21.1` | Existing Fabric prelaunch. | Loom-remapped screen, optional Mod Menu; 1.21.1 retains the optional Sodium API. |
| `neoforge-1.21.1` | Existing FML 4 graphics bootstrap. | Nested mapped companion, settings page and optional Sodium API. |
| `neoforge-26.1.2` | FML 11 graphics bootstrap checks physical client distribution and known data targets; does not assume `--launchTarget` must exist. | Candidate locator loads the client companion separately. File controls and optional input hooks. |

The nearest upstream contracts to inspect when updating these adapters are
[ModLauncher 8 argument handling](https://github.com/McModLauncher/modlauncher/blob/8.1/src/main/java/cpw/mods/modlauncher/ArgumentHandler.java),
[its service ordering](https://github.com/McModLauncher/modlauncher/blob/8.1/src/main/java/cpw/mods/modlauncher/TransformationServicesHandler.java),
[Forge 36 startup](https://github.com/MinecraftForge/MinecraftForge/blob/1.16.x/src/fmllauncher/java/net/minecraftforge/fml/loading/FMLServiceProvider.java),
[Forge 40 early visualization](https://github.com/MinecraftForge/MinecraftForge/blob/1.18.x/fmlloader/src/main/java/net/minecraftforge/fml/loading/progress/EarlyProgressVisualization.java),
[FML 11's window handler](https://github.com/neoforged/FancyModLoader/blob/11.0/loader/src/main/java/net/neoforged/fml/loading/ImmediateWindowHandler.java)
and the [NeoForge 26.1.2 MDK](https://github.com/NeoForgeMDKs/MDK-26.1.2-ModDevGradle/blob/main/gradle.properties).
Source inspection cannot prove a launcher's classloader sees every provider.
Test early window enabled and disabled, explicit overrides and server/data targets.

## Input and ABI

The additional optional Mixin path targets the runtime input utility
(`net.minecraft.class_3675` or `com.mojang.blaze3d.platform.InputConstants`)
and exact LWJGL callback calls rather than rewriting Minecraft methods. The
poll redirect looks for the LWJGL poll in `RenderSystem.flipFrame` or
`pollEvents`. A missing call site is allowed; normal callbacks remain available.
The mod’s core presentation path does not rely on batching. Check injection logs
on every new version. A hard redirect conflict with an unrelated mod still
requires testing and may need a loader-specific exclusion.

Batching never waits for a chunk to fill. Up to 256 records per chunk and 16,384
events per pass are consumed; excess stays queued. A per-record native check
guards window lifetime, cursor state and callback replacement. Text, focus and
other compatibility events stay on the ordered native path. A disabled or
unavailable backend does not allocate the batch buffer. An installed Ixeris
prevents Ember claiming input ownership.

The physical key map handles keypad keys, menu, F1–F24, navigation, modifiers
and common printable keys. Extended international layouts and IME composition
still need testing. SDL video acquisition is idempotent and termination drops
only Ember's video reference, not unrelated SDL subsystems.

The [LWJGL 3.4.1 binding table](https://github.com/LWJGL/lwjgl3/blob/3.4.1/modules/lwjgl/glfw/src/generated/java/org/lwjgl/glfw/GLFW.java)
also resolves `glfwGetWindowTitle`, and
[GLFWNativeCocoa](https://github.com/LWJGL/lwjgl3/blob/3.4.1/modules/lwjgl/glfw/src/generated/java/org/lwjgl/glfw/GLFWNativeCocoa.java)
resolves `glfwGetCocoaView`. Both are implemented. The OpenGL-only
[negative Vulkan probe contract](https://www.glfw.org/docs/latest/group__vulkan.html)
provides safe unsupported responses when clients inspect the separate Vulkan
function table. These probes do not enable Vulkan rendering.
