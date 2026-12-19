# Build and verify EmberSDL 0.8.0-alpha.1

## Source checkout

Start from a current EmberSDL checkout. The cumulative patch and source ZIP were
alternative ways to get the source **before** it landed on main; do not apply
them to the current checkout. To reproduce the original submission, the patch
is against [GlitchSlayed/EmberSDL at c7eacb6](https://github.com/GlitchSlayed/EmberSDL/commit/c7eacb6a82661e99a66be5bcf8def9ad0c20c829).
Use a clean worktree at that commit. The patch already includes the lifecycle fix;
do not apply a second lifecycle patch. Alternatively unpack the ZIP and work
inside its one top-level directory. It includes hidden workflow files and the wrapper.

```sh
git apply --check /path/to/EmberSDL-0.8.0-alpha.1-c7eacb6.patch
git apply /path/to/EmberSDL-0.8.0-alpha.1-c7eacb6.patch
# From either clean source tree, before edits or line-ending conversion:
sha256sum -c SOURCE_MANIFEST.sha256
```

The inventory hashes the tracked source bytes except the manifest itself. On a
current clone, just run the checksum command from the repository root.
The source ZIP does not include upstream Git history, Gradle caches, game files,
compiled mods or prebuilt desktop payloads.

## Local build

Run the Gradle wrapper on JDK 21. Install JDK 25 as well for the 26.1.2
targets. The first build requires the wrapper distribution, Stonecutter
0.9.7, loader dependencies and mapped workspaces, or an existing cache.

```sh
./gradlew projects
./gradlew :fabric-1.21.1:build
./gradlew build
# Fast target-only example for the lightweight adapter projects:
./gradlew -Pember.portsOnly=true :fabric-26.1.2:build
```

Use `gradlew.bat` on Windows. The module names in [gradle/targets.properties](gradle/targets.properties)
are the task prefixes; artifacts go to `<module>/build/libs/`.
The [README](README.md#build-with-stonecutter) shows how to stage a matching
CMake-built native and include it with `-Pember.localPlatform`. A Java-only
build cannot run without a compatible desktop payload. Each local JAR covers
one host, while a unified release JAR requires all six native libraries.

Desktop compilation needs Git, CMake 3.22+, a C11 compiler, and the platform's
development packages. macOS needs the Apple SDK and Objective-C. Linux needs
X11, Wayland, libdecor, xkbcommon, EGL and GL headers; the exact Ubuntu package
list is in [the native workflow](.github/workflows/native.yml). Test a
packaged JAR through the real loader; the six lightweight adapter targets
do not configure a development Minecraft launcher.

## Linux offscreen suite

```sh
sh gradlew -Pember.portsOnly=true :common:prepareBridgeSmoke
cmake -S native -B native/build -DSDL_BACKPORT_TESTS=ON -DSDL_UNIX_CONSOLE_BUILD=ON -DSDL_X11=OFF -DSDL_WAYLAND=OFF
cmake --build native/build --parallel 4
ctest --test-dir native/build --output-on-failure
python3 native/tests/smoke.py
python3 native/tests/batch_java_smoke.py native/build/libglfw_sdl.so
```

These tests need Mesa/EGL and exercise SDL, callbacks and LWJGL. Never package
an offscreen-only test library as a desktop payload.

## Release assembly and CI boundaries

Build real desktop libraries for every entry in `native/platforms.properties`
and stage each as `native/dist/<platform>/<filename>`. On a clean source tree:

```sh
sh gradlew -PnativeRelease build assembleRelease
python3 tools/verify-artifacts.py --release
```

- **Source checks**: offline contracts and Linux offscreen native/LWJGL tests;
  it does not initialize the heavyweight mapped workspaces.
- **Multiloader release JARs**: six native runners and one cached Stonecutter
  build for all ten variants and their checks, followed by
  format checks on all 60 payload placements and an artifact named
  `EmberSDL-ten-variants-unified-OS`. PE, Mach-O and ELF headers and CPU type
  are checked, not driver functionality. An ordinary manual workflow run does
  not trigger tag publication.
- The existing GitHub Releases job still publishes only the original four
  variants. Modrinth uses a separate protected `modrinth` environment and
  requires approval on a `v*` tag push that matches `mod_version`. Branch pushes,
  PRs and manual runs never publish.
- Before the first approved Modrinth release, add `MODRINTH_TOKEN` under
  **Settings → Environments → modrinth → Environment secrets**. Use a
  Modrinth account allowed to publish EmberSDL with `VERSION_CREATE`,
  `PROJECT_READ` and `VERSION_READ` scopes. Do not put the token in source,
  logs or a repo-wide secret. The configured project ID defaults to
  `qJjN89ho`; if your Modrinth dashboard shows a different ID, set the
  `MODRINTH_PROJECT_ID` environment variable there.
- The Gradle target list supplies all ten exact Modrinth version rows. The
  workflow reuses the packaging job's universal JARs, checks project access and
  conflicting version numbers, and verifies each JAR's SHA-512 before sending
  it. Identical versions are skipped on rerun. CI packaging does not certify
  live-game, modpack or hardware compatibility.

See [validation](docs/VALIDATION.md) for the scope of tests on this source snapshot.
