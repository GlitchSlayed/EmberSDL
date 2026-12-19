"""Run dependency-free tests, not a replacement for Gradle or client launches."""
import argparse
import importlib.util
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import tomllib
import zipfile

from targets import ROOT, targets

TESTS = ROOT / "tools/tests"
BASE = ROOT / 'common/src/main/java/dev/sdlbackport'
JAVA = os.environ.get('JAVA', 'java')
JAVAC = [shutil.which('javac')] if shutil.which('javac') else [JAVA, '-m', 'jdk.compiler/com.sun.tools.javac.Main']


def run(command, directory):
    subprocess.run([str(x) for x in command], cwd=directory, check=True)


def compile_java(classes, sources, target):
    classes.mkdir(exist_ok=True, parents=True)
    version = subprocess.check_output([*JAVAC, '-version'], text=True, stderr=subprocess.STDOUT)
    compiler = int(re.search(r'javac (\d+)', version).group(1))
    level = min(compiler, target)
    if not shutil.which('javac'):
        # Minimal Java images can expose the compiler module but not ct.sym.
        args = ['-source', str(level), '-target', str(level), '-Xlint:-options']
        print(f'Java {compiler} syntax/bytecode fixture at level {level}, no platform API check', flush=True)
    else:
        args = ['--release', str(level)]
    if level != target:
        print(f'NOTE: target Java {target} not available; this is not target-level compilation', flush=True)
    run([*JAVAC, *args, '-proc:none', '-encoding', 'UTF-8', '-d', classes, *sources], classes)


def fixture_payloads(classes):
    for line in (ROOT / 'native/platforms.properties').read_text().splitlines():
        if not line or line.startswith('#'):
            continue
        platform, filename = line.split('=')
        p = classes / 'natives' / platform / filename
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_bytes(b'fixture')  # Only tested for byte-exact extraction. Never loaded.


def matrix_test(temp):
    matrix = targets()
    assert len(matrix) == 10
    expected = {loader + '-' + mc for mc in ('1.16.5', '1.18.2', '1.20.1', '1.21.1', '26.1.2')
                for loader in ('fabric', 'neoforge' if mc in ('1.21.1', '26.1.2') else 'forge')}
    assert set(matrix) == expected
    for target in matrix.values():
        if target.kind == 'full':
            assert (ROOT / target.name / 'build.gradle').is_file()
            assert (ROOT / f'build.{target.loader}.gradle.kts').is_file()
            continue
        resources = ROOT / 'ports' / target.entry / 'resources'
        for file in (resources / 'META-INF/services').glob('*'):
            java = file.read_text().strip().replace('.', '/') + '.java'
            assert (resources.parent / 'java' / java).is_file(), file
        if target.kind == 'service':
            assert (resources / 'META-INF/services/cpw.mods.modlauncher.api.ITransformationService').is_file()
            continue
        for file in list(resources.rglob('*.json')) + list(resources.rglob('*.toml')):
            text = file.read_text()
            for k, v in [('minecraft', target.minecraft), ('loader_version', target.loader_version),
                         ('java_release', str(target.java)), ('mod_version', 'fixture')]:
                text = text.replace('${' + k + '}', v)
            assert '${' not in text
            if file.suffix == '.json':
                data = json.loads(text)
                assert data['environment'] == 'client' and data['depends']['minecraft'] == target.minecraft
            else:
                deps = tomllib.loads(text)['dependencies']['sdlbackport']
                assert any(d['versionRange'] == '[' + target.minecraft + ']' for d in deps)
    platforms = {line.split('=')[0] for line in (ROOT / 'native/platforms.properties').read_text().splitlines()
                 if '=' in line and not line.startswith('#')}
    assert platforms == {osname + '-' + cpu for osname in ('linux', 'windows', 'macos') for cpu in ('x86_64', 'arm64')}
    print('PASS source inventory: 10 exact nodes, loader templates and six native targets')


def export_inventory():
    # Static source inventory only. The native smoke suite checks a real dynamic library.
    header = (ROOT / 'native/glfw3.h').read_text()
    source = (ROOT / 'native/glfw_sdl.c').read_text() + (ROOT / 'native/vulkan_unavailable.h').read_text()
    declarations = re.compile(r'GLFWAPI\s+[^\n;(]+?\b(glfw\w+)\s*\(')
    required = set(declarations.findall(header))
    available = set(declarations.findall(source))
    available.update('glfwSet' + name + 'Callback' for name in re.findall(r'\bB?CB\(([A-Za-z]+),', source)
                     if name != 'N')
    native_names = {'glfwGetCocoaMonitor', 'glfwGetCocoaWindow', 'glfwGetCocoaView',
                    'glfwGetWin32Adapter', 'glfwGetWin32Monitor', 'glfwGetWin32Window',
                    'glfwGetX11Display', 'glfwGetX11Adapter', 'glfwGetX11Monitor', 'glfwGetX11Window',
                    'glfwSetX11SelectionString', 'glfwGetX11SelectionString',
                    'glfwGetWaylandDisplay', 'glfwGetWaylandMonitor', 'glfwGetWaylandWindow'}
    assert len(required) == 124 and 'glfwGetWindowTitle' in required, len(required)
    assert not (required | native_names) - available, sorted((required | native_names) - available)
    print(f'PASS source-level symbol names: {len(required)} GLFW + {len(native_names)} desktop handles')


def celeritas_test():
    spec = importlib.util.spec_from_file_location('upstream', ROOT / 'tools/check-celeritas-source.py')
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    matrix = targets()
    fixture = """
        CeleritasTarget("1.20.1", listOf("fabric", "forge")),
        // CeleritasTarget("1.18.2", listOf("fabric")),
        CeleritasTarget("1.21.1", listOf("neoforge", "fabric")),
        /* CeleritasTarget("1.16.5", listOf("fabric")) */
        CeleritasTarget("26.1.2", listOf("neoforge")),
        CeleritasTarget("1.16.5", listOf("forge")),
        CeleritasTarget("1.18.2", listOf("forge")),
        CeleritasTarget("1.12.2", listOf("forge")),
    """
    expected = set(json.loads((ROOT / 'tools/renderer-matrix.json').read_text())['celeritas'])
    actual = module.matches(fixture, matrix)
    assert len(actual) == 7 and 'fabric-1.21.1' in actual
    head = 'b' * 40
    module.verify(head, head, '', actual, expected)
    for remote, dirty, pairs in [('a' * 40, '', actual), (head, 'dirty', actual), (head, '', set())]:
        try:
            module.verify(head, remote, dirty, pairs, expected)
            raise AssertionError('should not accept a stale or modified source checkout')
        except ValueError:
            pass
    print('PASS Celeritas source-policy fixture: seven overlaps; stale, dirty and changed matrix rejected')


def renderer_test(temp):
    spec = importlib.util.spec_from_file_location("renderer", ROOT / 'tools/check-renderer.py')
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    checks = 0
    matrix = targets()
    for name, rows in module.MATRIX.items():
        assert len(rows) == len(set(rows)) and not set(rows) - set(matrix)
        for row in rows:
            target = matrix[row]
            metadata = {'fabric': 'fabric.mod.json', 'forge': 'META-INF/mods.toml',
                        'neoforge': 'META-INF/neoforge.mods.toml'}[target.loader]
            uid = 'embeddium' if name == 'celeritas' else name
            fixture = temp / 'renderer-fixture.jar'
            with zipfile.ZipFile(fixture, 'w') as jar:
                if target.loader == 'fabric':
                    contents = json.dumps({'id': uid, 'name': name.title(), 'depends': {'minecraft': target.minecraft}})
                else:
                    contents = f'[[mods]]\nmodId="{uid}"\ndisplayName="{name.title()}"\n'
                jar.writestr(metadata, contents)
            assert module.inspect(fixture, target.loader)[0] == name
            checks += 1
    assert module.classify('celeritas', 'Celeritas') == 'celeritas'
    assert module.classify('unrelated', 'Celeritas Companion') is None
    print(f'PASS {checks} renderer metadata fixtures, including the Celeritas/Embeddium ID overlap')


def main():
    if not __debug__:
        sys.exit('Run without -O')
    parser = argparse.ArgumentParser()
    parser.add_argument('--core-only', action='store_true')
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix='ember-contracts-') as tmp:
        temp = Path(tmp)
        matrix_test(temp)
        renderer_test(temp)
        celeritas_test()
        export_inventory()
        cases = [('presentation', []), ('vulkan_unavailable', []), ('queue', ['-DEMBER_MOCK_GL'])]
        if sys.platform.startswith('linux'):
            cases.append(('linux_hints', ['-ldl']))
        for case, flags in cases:
            binary = temp / case
            run([os.environ.get('CC', 'cc'), '-std=c11', '-Wall', '-Wextra', '-Werror',
                 ROOT / f'native/tests/{case}_test.c', *flags, '-o', binary], temp)
            run([binary], temp)
        classes = temp / 'core'
        compile_java(classes, [BASE / 'EmberConfig.java', BASE / 'InputCompatibility.java',
                               BASE / 'bootstrap/NativeBootstrap.java', TESTS / 'CoreContracts.java'], 8)
        fixture_payloads(classes)
        run([JAVA, f'-Djava.io.tmpdir={temp}', '-cp', classes, 'dev.sdlbackport.CoreContracts'], temp)
        if not args.core_only:
            sys.path.insert(0, str(TESTS))
            import adapter_contracts, screen_contracts
            screen_contracts.check(ROOT, temp, compile_java, JAVA)
            adapter_contracts.check(ROOT, temp, targets(), compile_java, fixture_payloads, JAVA)
        print('PASS offline checks only. No Gradle, SDL library, GPU, game or real loader was exercised.')


if __name__ == '__main__':
    main()
