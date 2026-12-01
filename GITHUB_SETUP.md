# Put Ember SDL on GitHub

This is the full source snapshot for Ember SDL 0.7.1-alpha by GlitchSlayed:
common Java/native code, four loader/version builds, wrapper, logo, licenses,
tests and GitHub Actions workflows. Build dependencies are downloaded, not vendored.

## Import and build

1. Extract `EmberSDL-source.zip` and copy the **contents of its EmberSDL folder**
   to your repository root. Include `.github`, `.gitignore` and `.gitattributes`.
2. Commit and push. **Source checks** builds all four variants and checks their
   final metadata, Java bytecode targets, companion isolation and mixin refmaps.
   It also runs the shared native offscreen tests and Java batching smoke test.
3. Run **Actions → Multiloader release JARs**. It also runs on pushes/PRs.
4. After every native job and the final packaging job succeeds, download
   **EmberSDL-four-variants-unified-OS**. Choose the mod JAR for your Minecraft
   version and loader; install only that one. Ignore `-sources.jar` files.

The output is four JARs: Forge 1.20.1, Fabric 1.20.1, NeoForge 1.21.1 and Fabric
1.21.1. Each contains all nine required OS/CPU native libraries. “Unified” refers
to operating systems, not mixing incompatible Minecraft/loader versions.

No repository secrets are required. Workflows upload artifacts, not public GitHub
Releases. The native inventory is `native/platforms.properties`. Missing native
builds, including BSD, block release packaging; never substitute Linux binaries
for BSD libraries. The final check validates PE/Mach-O/ELF formats and CPU types.

The ZIP excludes upstream `.git` history/remotes, caches, test downloads and
compiled binaries. It is ready for `git init` or importing into an existing repo.
`SOURCE_MANIFEST.sha256` records the included source file hashes.

## Local builds

Use a full JDK 21. Gradle 9.4.1 is supplied through the wrapper. Java 17 is the
compilation target for 1.20.1; Java 21 for 1.21.1.

```sh
chmod +x gradlew
./gradlew build
python3 tools/verify-artifacts.py
```

Each loader module puts artifacts in its own `build/libs`. Local JARs carry
`-local` and only include staged natives. They are not complete cross-platform
releases. Once all nine desktop payloads are present in `native/dist`:

```sh
./gradlew clean
./gradlew -PnativeRelease check assembleRelease
python3 tools/verify-artifacts.py
for jar in {forge-1.20.1,fabric-1.20.1,neoforge-1.21.1,fabric-1.21.1}/build/libs/EmberSDL-*.jar; do
  case "$jar" in *-sources.jar) continue;; esac
  python3 native/ci/verify-unified.py "$jar"
done
```

Native development headers and build instructions are in README.md. Offscreen
test libraries must not be used as desktop release payloads.

## Validation limits

A successful build and metadata check is not a Minecraft launch. The new loader
combinations need in-game validation, particularly Forge early-window handoff,
Fabric mixin conflicts and older Sodium/Embeddium setups. The 1.20.1 builds use
Forge Config / Mod Menu because Sodium's modern public config API is unavailable
on that version.

Only Linux x86-64 native builds have been run locally. Windows/macOS/ARM/BSD
workflow jobs still need their first real CI run. BSD runners require permission
to run the third-party `vmactions` actions; runner images/packages may change.
BSD launchers also need working native libraries for the rest of Minecraft.
No prebuilt all-platform release is included in this source archive.
