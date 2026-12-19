"""Build and verify a single desktop client JAR. No release, tag or publication."""
import argparse
import os
import platform
import shutil
import subprocess
import sys

from targets import ROOT, targets


def run(*args):
    print('+', *args, flush=True)
    subprocess.run([str(arg) for arg in args], cwd=ROOT, check=True)


def local_platform():
    os_name = {'Linux': 'linux', 'Darwin': 'macos', 'Windows': 'windows'}.get(platform.system())
    cpu = {'amd64': 'x86_64', 'x86_64': 'x86_64', 'arm64': 'arm64', 'aarch64': 'arm64'}.get(platform.machine().lower())
    if not os_name or not cpu:
        raise SystemExit(f'Unsupported build host: {platform.system()} {platform.machine()}')
    return f'{os_name}-{cpu}'


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('target', choices=targets())
    args = cli.parse_args()
    target = targets()[args.target]
    host = local_platform()
    platforms = dict(row.split('=') for row in (ROOT / 'native/platforms.properties').read_text().splitlines()
                     if row and not row.startswith('#'))
    filename = platforms[host]
    build = ROOT / 'native/build-desktop'
    tree = build / host
    if not shutil.which('cmake'):
        cli.error('CMake 3.22+ is required. See GITHUB_SETUP.md for desktop build prerequisites.')
    run('cmake', '-S', ROOT / 'native', '-B', tree, '-DCMAKE_BUILD_TYPE=Release', '-DSDL_BACKPORT_TESTS=OFF')
    run('cmake', '--build', tree, '--target', 'glfw_sdl', '--config', 'Release', '--parallel', '4')
    candidates = [p for p in tree.rglob(filename) if p.is_file()]
    if len(candidates) != 1:
        cli.error(f'Expected exactly one newly built {filename}, got {candidates}')
    destination = build / 'staged' / host / filename
    destination.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(candidates[0], destination)
    wrapper = [ROOT / 'gradlew.bat'] if os.name == 'nt' else ['sh', './gradlew']
    flags = [f'-Pember.localPlatform={host}']
    if target.kind != 'full':
        flags.append('-Pember.portsOnly=true')
    run(*wrapper, *flags, f':{target.name}:build')
    run(sys.executable, ROOT / 'tools/verify-artifacts.py', '--target', target.name, '--local-platform', host)
    print(f'Built and inspected {target.artifact()}. No game or renderer was launched.')


if __name__ == '__main__':
    main()
