"""Check a user's Celeritas checkout against TauMC HEAD without running its build."""
import argparse
import json
from pathlib import Path
import re
import subprocess
from targets import ROOT, targets

UPSTREAM = "https://git.taumc.org/embeddedt/celeritas.git"
BRANCH = "refs/heads/stonecutter"


def matches(settings, matrix):
    """Only parse the upstream, literal CeleritasTarget declarations for modern versions."""
    code = re.sub(r'/\*.*?\*/', '', settings, flags=re.S)
    code = re.sub(r'//[^\n]*', '', code)
    rows = set()
    for version, loaders in re.findall(r'CeleritasTarget\(\s*"([\d.]+)"\s*,\s*listOf\(([^)]*)\)', code):
        rows.update(f'{loader}-{version}' for loader in re.findall(r'"(neoforge|forge|fabric)"', loaders))
    if not rows:
        raise ValueError('Upstream declarations changed; inspect settings.gradle.kts before updating the matrix.')
    return rows & set(matrix)


def verify(head, origin, dirty, actual, expected):
    if not re.fullmatch('[a-f0-9]{40}', head) or head != origin:
        raise ValueError(f'Checkout is not upstream stonecutter HEAD: checkout={head}, upstream={origin}')
    if dirty:
        raise ValueError('Checkout has local changes; use a fresh source checkout for comparison')
    if actual != expected:
        raise ValueError(f'Upstream target change: new={sorted(actual-expected)}, absent={sorted(expected-actual)}')


def git(*args):
    return subprocess.check_output(['git', *args], text=True, timeout=45).strip()


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('checkout', type=Path)
    args = cli.parse_args()
    try:
        ref = git('ls-remote', '--exit-code', '--heads', UPSTREAM, BRANCH).split()
        if len(ref) != 2 or ref[1] != BRANCH:
            raise ValueError('Could not establish upstream branch HEAD')
        source = str(args.checkout.resolve())
        head = git('-C', source, 'rev-parse', 'HEAD')
        dirty = git('-C', source, 'status', '--porcelain')
        settings = git('-C', source, 'show', 'HEAD:settings.gradle.kts')
        actual = matches(settings, targets())
        expected = set(json.loads((ROOT / 'tools/renderer-matrix.json').read_text())['celeritas'])
        verify(head, ref[0], dirty, actual, expected)
    except (ValueError, OSError, subprocess.SubprocessError) as error:
        cli.error(f'No verified upstream comparison: {error}')
    print(f'Celeritas stonecutter HEAD {head}; tracked pairs: {", ".join(sorted(actual))}')
    print('Source comparison only. Record this SHA alongside the built JAR checksum and test output.')


if __name__ == '__main__':
    main()
