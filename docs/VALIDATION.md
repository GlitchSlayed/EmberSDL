# 0.7.0-alpha validation — 2026-12-01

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
compatibility, real input-to-display latency, or Windows/macOS/ARM/BSD runtime.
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
