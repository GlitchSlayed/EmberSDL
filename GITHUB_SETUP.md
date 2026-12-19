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

Run the wrapper on JDK 21. Install JDK 25 as well for the latest game nodes;
Gradle toolchain discovery is enabled. Gradle 9.4.1, Stonecutter 0.9.7, loader
APIs, the mapped workspaces and the pinned SDL sources require network access or
a suitable cache. Python tools use 3.11+ (including `tomllib`). Native compilation
needs Git, CMake 3.22+ and a C11 compiler; macOS also needs the Apple SDK and
Objective-C. Use a host-matching compiler/SDK. Linux needs X11, Wayland,
libdecor, xkbcommon, EGL and GL development packages. The exact Ubuntu packages
are in [the native workflow](.github/workflows/native.yml).

```sh
python3 tools/check-offline.py
python3 tools/build-local.py forge-1.18.2
# Other examples:
python3 tools/build-local.py neoforge-26.1.2
python3 tools/build-local.py fabric-1.16.5
```

Each helper run stages the host binary separately, verifies its format and CPU,
and checks the requested loader's final metadata / class layout under
`<node>/build/libs/`. These are `-local` JARs for one host. Use a clean checkout;
the verifier rejects ambiguous leftover JARs. It does not launch a client.

To inspect/build the graph without building native libraries:

```sh
sh gradlew projects
sh gradlew build :common:prepareBridgeSmoke
python3 tools/verify-artifacts.py
# Faster: six adapter nodes only, no full mapped game workspaces
sh gradlew -Pember.portsOnly=true build
python3 tools/verify-artifacts.py --ports-only
# Individual example
sh gradlew -Pember.portsOnly=true :fabric-26.1.2:build
```

Use `gradlew.bat` on Windows. A bare Java build packages only allowed files
already present in `native/dist`; without a native binary it cannot run.
The six bridge nodes use a Java-only compile classpath, not a development
Minecraft launch environment. Test the packaged JAR in a real loader profile.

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
- The existing `v*` tag jobs publish only the original four targets to GitHub and
  Modrinth. Do not tag a release until the real native, loader, renderer and
  hardware tests pass. No new target is published merely by adding it to the
  Stonecutter manifest.

See [validation](docs/VALIDATION.md) for the scope of tests on this source snapshot.
