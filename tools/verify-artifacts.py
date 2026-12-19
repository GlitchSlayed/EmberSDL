"""Check actual production output, not source-only fixtures. No launch is implied."""
import argparse
import io
import json
import re
import struct
import subprocess
import sys
import tomllib
import zipfile
from contextlib import ExitStack

from targets import ROOT, targets

BASE = 'dev/sdlbackport/'
BOOT = BASE + 'bootstrap/'
SERVICE = 'META-INF/services/'
COMPANION = 'META-INF/sdlbackport/companion.jar'


def service(jar, interface):
    name = jar.read(SERVICE + interface).decode().strip()
    path = name.replace('.', '/') + '.class'
    assert path.startswith(BOOT) and path in jar.namelist(), (interface, name)
    return path


def verify(target, path):
    with ExitStack() as stack:
        outer = stack.enter_context(zipfile.ZipFile(path))
        names = set(outer.namelist())
        assert BOOT + 'NativeBootstrap.class' in names
        for name in names:
            if name.startswith(BOOT) and name.endswith('.class'):
                data = outer.read(name)
                assert b'org/lwjgl/' not in data and b'net/minecraft/' not in data, name
        assert (COMPANION in names) == target.nested
        game = outer
        if target.nested:
            game = stack.enter_context(zipfile.ZipFile(io.BytesIO(outer.read(COMPANION))))
            assert BASE + 'EmberSettings.class' not in names
            assert not any(n.startswith(BOOT) for n in game.namelist())
            if target.loader == "neoforge":
                for api in ("earlywindow.GraphicsBootstrapper", "locating.IModFileCandidateLocator"):
                    service(outer, "net.neoforged.neoforgespi." + api)
            else:
                service(outer, "net.minecraftforge.forgespi.locating.IModLocator")
                if target.kind == 'full':
                    service(outer, "net.minecraftforge.fml.loading.ImmediateWindowProvider")
                assert b'MixinConfigs: ember-sdl.mixins.json' in game.read("META-INF/MANIFEST.MF")
        for jar in ([outer] if game is outer else [outer, game]):
            assert len(jar.namelist()) == len(set(jar.namelist())), "duplicate entries"
            assert jar.testzip() is None, "CRC failure"
            for name in jar.namelist():
                if not name.endswith('.class'):
                    continue
                assert name.startswith(BASE), ("unexpected bundled dependency", name)
                data = jar.read(name)
                major = struct.unpack_from('>H', data, 6)[0]
                assert major <= target.java + 44, (target.name, name, major)
                if target.loader == 'fabric':
                    assert b'net/minecraftforge/' not in data and b'net/neoforged/' not in data, name
        for name in ('EmberSettings', 'EmberConfig'):
            assert BASE + name + '.class' in game.namelist()
        if target.kind == 'service':
            service(outer, 'cpw.mods.modlauncher.api.ITransformationService')
            assert 'META-INF/mods.toml' not in names
            assert BASE + 'BatchedInput.class' not in names
            assert b'EmberSDL-Target: forge-1.16.5' in outer.read('META-INF/MANIFEST.MF')
            return

        if target.loader == 'fabric':
            meta = json.loads(game.read('fabric.mod.json'))
            assert meta['environment'] == 'client' and meta['authors'] == ['GlitchSlayed']
            assert meta['depends']['minecraft'] == target.minecraft
            assert meta['depends']['java'] == '>=' + str(target.java)
            assert meta['depends']['fabricloader'] == '>=' + target.loader_version
            for stage in ('preLaunch', 'client'):
                for entry in meta['entrypoints'][stage]:
                    assert entry.replace('.', '/') + '.class' in names
        else:
            key = 'META-INF/neoforge.mods.toml' if target.loader == 'neoforge' else 'META-INF/mods.toml'
            meta = tomllib.loads(game.read(key).decode())
            assert meta['mods'][0]['authors'] == 'GlitchSlayed'
            deps = {item['modId']: item['versionRange'] for item in meta['dependencies']['sdlbackport']}
            assert deps['minecraft'] == '[' + target.minecraft + ']'
            assert deps[target.loader].startswith('[' + target.loader_version + ',')
            assert BASE + 'SdlBackport.class' in game.namelist()
        assert '${' not in str(meta)
        assert 'assets/sdlbackport/textures/gui/logo.png' in game.namelist()
        mixin = json.loads(game.read('ember-sdl.mixins.json'))
        expected = {'InputBatchMixin', 'EventPollMixin'}
        if target.kind == 'full':
            expected.add('IxerisInputMixin')
        assert set(mixin['client']) == expected
        assert mixin['plugin'] == 'dev.sdlbackport.EmberMixinPlugin'
        for name in expected:
            assert BASE + 'mixin/' + name + '.class' in game.namelist()
        for name in ('BatchedInput', 'EmberMixinPlugin', 'LoaderCompat'):
            assert BASE + name + '.class' in game.namelist()
        if target.kind == 'bridge':
            assert 'refmap' not in mixin
            inputs = game.read(BASE + "mixin/InputBatchMixin.class")
            assert b'net.minecraft.class_3675' in inputs and b'com.mojang.blaze3d.platform.InputConstants' in inputs
            assert b'glfwPollEvents' in game.read(BASE + "mixin/EventPollMixin.class")
            return
        for name in ('EmberScreen', 'VersionScreen'):
            assert BASE + name + '.class' in game.namelist()
        if target.loader != 'neoforge':
            refmap = json.loads(game.read(mixin['refmap']))
            mappings = refmap.get('mappings', {}).get('dev/sdlbackport/mixin/InputBatchMixin', {})
            assert set(mappings) >= {'setupKeyboardCallbacks', 'setupMouseCallbacks'}, 'missing production selectors'
            adapter = game.read(BASE + 'VersionScreen.class')
            if target.loader == 'fabric':
                assert b'net/minecraft/class_437' in adapter, 'Fabric game classes were not remapped'
            else:
                assert re.search(rb'm_[0-9]+_', adapter), 'Forge companion was not reobfuscated'


if __name__ == '__main__':
    if not __debug__:
        sys.exit('Run without -O to enable validation')
    cli = argparse.ArgumentParser()
    cli.add_argument('--target', choices=targets())
    cli.add_argument('--local-platform', help='also require exactly this one real local payload')
    cli.add_argument('--ports-only', action='store_true')
    cli.add_argument('--release', action='store_true', help='also require six real desktop payloads per JAR')
    args = cli.parse_args()
    if args.local_platform and args.release:
        cli.error('--local-platform conflicts with --release')
    if args.target and args.ports_only:
        cli.error('--target conflicts with --ports-only')
    for target in targets().values():
        if args.target and args.target != target.name:
            continue
        if args.ports_only and target.kind == 'full':
            continue
        jar = target.artifact()
        verify(target, jar)
        if args.local_platform:
            assert jar.name.endswith('-local.jar'), jar
            subprocess.run([sys.executable, str(ROOT / 'native/ci/verify-unified.py'), str(jar),
                            '--local-platform', args.local_platform], check=True)
        if args.release:
            assert not jar.name.endswith('-local.jar'), jar
            subprocess.run([sys.executable, str(ROOT / 'native/ci/verify-unified.py'), str(jar)], check=True)
        print('PASS', target.name, 'loader packaging, class levels, isolation and entry points')
