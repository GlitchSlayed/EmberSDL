# Renderer compatibility targets

Ember owns window creation, GLFW-compatible input and OpenGL presentation. It
does not patch renderer internals, require or embed a renderer, or alter a
renderer’s own frame limit. Test **one** renderer at a time, plus vanilla.
These are intended test pairs, **not** a list of passed game launches.

| Minecraft | [Sodium](https://modrinth.com/mod/sodium) | [Embeddium](https://modrinth.com/mod/embeddium) | [Celeritas](https://git.taumc.org/embeddedt/celeritas) |
|---|---|---|---|
| 1.16.5 | Fabric | Forge | Forge |
| 1.18.2 | Fabric | Forge | Forge |
| 1.20.1 | Fabric | Forge, Fabric | Forge, Fabric |
| 1.21.1 | Fabric, NeoForge | NeoForge | Fabric, NeoForge |
| 26.1.2 | Fabric, NeoForge | Not tracked | NeoForge |

Use the latest upstream build for that **specific** loader and game. Do not use
the newest release of an unrelated Minecraft version. Sodium's optional public
configuration API integration is compiled only for 1.21.1. A compatible renderer
need not provide that API. The full Ember settings page and properties file do
not depend on Sodium. No private Embeddium or Celeritas settings classes are
linked. Source compatibility may change without notice.

## Current Celeritas source, not a third-party binary

The upstream [default branch](https://git.taumc.org/embeddedt/celeritas) showed
`22de326e5411c9a74a48179822a5b591c2efaec2` on 2026-12-19. This records the
reviewed branch tip, **not a pin**. Its [Stonecutter targets](https://git.taumc.org/embeddedt/celeritas/src/branch/stonecutter/settings.gradle.kts)
include the seven pairs above. There is no Fabric 26.1.2 target in those
declarations. Its [metadata](https://git.taumc.org/embeddedt/celeritas/src/branch/stonecutter/gradle.properties)
uses the `embeddium` ID, so do not treat the ID alone as proof of which renderer
is installed. Upstream documents source distribution rather than supported
third-party production mod JARs.

For each test session, use a fresh checkout of upstream `stonecutter`. From the
EmberSDL root, after reviewing the checked-out source:

```sh
git clone --depth 1 --branch stonecutter https://git.taumc.org/embeddedt/celeritas.git ../celeritas-current
python3 tools/check-celeritas-source.py ../celeritas-current
# Follow the current upstream build instructions (JDK 25 for its Gradle daemon).
(cd ../celeritas-current && sh gradlew -Pceleritas_target_versions=1.18.2 packageJar)
python3 tools/check-renderer.py forge-1.18.2 /path/to/the/forge-1.18.2-renderer.jar
```

The source check reads remote HEAD using Git, rejects stale or dirty checkouts
and compares the literal target declarations against `tools/renderer-matrix.json`.
It does not update a checkout, run upstream Gradle, download a renderer JAR or
fall back to a release tag on failure. A change in their DSL requires review.
The separate JAR inspection tool reads loader metadata without loading classes.
It recognizes Celeritas by its own ID or an Embeddium ID with a Celeritas name.
Ambiguous metadata still requires manual source matching. It does not resolve
all loader version expressions or establish which source produced a binary.

## Release gate per pair

1. Record both source SHAs or release IDs, JAR hashes, OS/CPU, GPU/driver, JVM,
   Minecraft, loader, LWJGL version, display driver, and renderer dependencies.
   Validate the declared Minecraft range in addition to the loader metadata.
2. Start a clean client with the renderer only, then add Ember. Verify backend
   selection precedes GLFW, renderer initialization succeeds and no competing
   provider or redirect is reported. Confirm the built-in options screen, if
   present, and settings persistence across restart.
3. Use a disposable world: move, type, open menus, play with mouse capture,
   resize, Alt-Tab, toggle fullscreen and change displays. Look for black frames,
   missing callbacks and duplicate inputs. Run the [presentation A/B](PRESENTATION.md).
4. Test optional batching separately; confirm `Batched input polling active`
   rather than assuming the property installed a hook. Check callback replacement,
   resource reload and clean shutdown. With Ixeris installed, expect Ember's
   input redirects to stay disabled. Check the original four's additional raw-input
   guard separately on Windows.
5. Confirm `-Dsdlbackport.disabled=true` and a caller-supplied native library
   retain the existing backend. On FML verify server/data launches do not select
   SDL. A metadata pass is not a substitute for these checks.
