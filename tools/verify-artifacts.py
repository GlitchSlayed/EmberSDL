"""Verify loader metadata, class targets, bootstrap isolation and production refmaps.
Run after ./gradlew build. No Minecraft launch or desktop test is implied.
"""
from pathlib import Path
import io, json, re, struct, tomllib, zipfile
root = Path(__file__).resolve().parents[1]
modules = ('forge-1.20.1', 'fabric-1.20.1', 'neoforge-1.21.1', 'fabric-1.21.1')
for module in modules:
    candidates = [p for p in (root/module/'build/libs').glob('*.jar') if not p.name.endswith(('-sources.jar', '-dev.jar'))]
    assert len(candidates) == 1, (module, candidates, 'use clean build directories')
    with zipfile.ZipFile(candidates[0]) as outer:
        names = outer.namelist()
        assert 'dev/sdlbackport/bootstrap/NativeBootstrap.class' in names
        bootstrap = outer.read('dev/sdlbackport/bootstrap/NativeBootstrap.class')
        assert b'org/lwjgl' not in bootstrap and b'net/minecraft' not in bootstrap
        if module.startswith('fabric'):
            meta = json.loads(outer.read('fabric.mod.json'))
            assert meta['environment'] == 'client'
            assert meta['authors'] == ['GlitchSlayed']
            assert meta['depends']['minecraft'] == module.split('-', 1)[1]
            assert meta['entrypoints']['preLaunch']
            assert 'META-INF/sdlbackport/companion.jar' not in names
            game = outer
        else:
            assert 'dev/sdlbackport/EmberSettings.class' not in names
            game = zipfile.ZipFile(io.BytesIO(outer.read('META-INF/sdlbackport/companion.jar')))
            path = 'META-INF/neoforge.mods.toml' if module.startswith('neoforge') else 'META-INF/mods.toml'
            meta = tomllib.loads(game.read(path).decode())
            assert meta['mods'][0]['authors'] == 'GlitchSlayed'
            assert 'dev/sdlbackport/bootstrap/NativeBootstrap.class' not in game.namelist()
        assert '${' not in str(meta)
        for name in ('EmberSettings', 'EmberScreen', 'BatchedInput', 'VersionScreen'):
            assert f'dev/sdlbackport/{name}.class' in game.namelist()
        assert 'assets/sdlbackport/textures/gui/logo.png' in game.namelist()
        mixin = json.loads(game.read('ember-sdl.mixins.json'))
        assert set(mixin['client']) == {'InputBatchMixin', 'EventPollMixin', 'IxerisInputMixin'}
        assert mixin['plugin'] == 'dev.sdlbackport.EmberMixinPlugin'
        assert 'dev/sdlbackport/EmberMixinPlugin.class' in game.namelist()
        assert 'dev/sdlbackport/LoaderCompat.class' in game.namelist()
        if not module.startswith('neoforge'):
            refmap = json.loads(game.read(mixin['refmap']))
            mappings = refmap.get('mappings', {}).get('dev/sdlbackport/mixin/InputBatchMixin', {})
            assert set(mappings) >= {'setupKeyboardCallbacks', 'setupMouseCallbacks'}, (module, 'missing production selectors')
            adapter = game.read('dev/sdlbackport/VersionScreen.class')
            if module.startswith('fabric'):
                assert b'net/minecraft/class_437' in adapter, 'Fabric game classes were not remapped'
            else:
                assert re.search(rb'm_[0-9]+_', adapter), 'Forge companion was not reobfuscated'
        maximum = 61 if '1.20.1' in module else 65
        for jar in ([outer] if game is outer else [outer, game]):
            for name in jar.namelist():
                if name.endswith('.class'):
                    assert struct.unpack_from('>H', jar.read(name), 6)[0] <= maximum, (module, name)
        if module.startswith('fabric'):
            for name in game.namelist():
                if name.endswith('.class'):
                    data = game.read(name)
                    assert b'net/minecraftforge/' not in data and b'net/neoforged/' not in data, name
        print('PASS', module, 'metadata, class targets, bootstrap isolation and mixin packaging')
