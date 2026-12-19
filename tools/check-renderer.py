"""Read optional renderer metadata without executing the JAR or depending on its API."""
import argparse
import json
import tomllib
import zipfile
from pathlib import Path

from targets import ROOT, targets

MATRIX = json.loads((ROOT / 'tools/renderer-matrix.json').read_text())


def classify(mod_id, title):
    mod_id, title = mod_id.lower(), title.lower()
    # Celeritas inherits the embeddium ID on some branches.
    if mod_id == 'celeritas' or mod_id == 'embeddium' and 'celeritas' in title:
        return 'celeritas'
    if mod_id in ('sodium', 'embeddium'):
        return mod_id
    return None


def inspect(path, loader):
    meta = {'fabric': 'fabric.mod.json', 'forge': 'META-INF/mods.toml',
            'neoforge': 'META-INF/neoforge.mods.toml'}[loader]
    with zipfile.ZipFile(path) as jar:
        if meta not in jar.namelist():
            raise ValueError(f'not a top-level {loader} renderer JAR: missing {meta}')
        if jar.getinfo(meta).file_size > 1024 * 1024:
            raise ValueError('unexpectedly large renderer metadata')
        raw = jar.read(meta).decode()
        if loader == 'fabric':
            data = json.loads(raw)
            records = [(data['id'], data.get('name', ''), data.get('version', 'unknown'),
                        data.get('depends', {}).get('minecraft', 'unspecified'))]
        else:
            data = tomllib.loads(raw)
            records = []
            for mod in data.get('mods', []):
                depends = data.get('dependencies', {}).get(mod['modId'], [])
                game = next((d.get('versionRange') for d in depends if d.get('modId') == 'minecraft'), None)
                records.append((mod['modId'], mod.get('displayName', ''), mod.get('version', ''), game))
    for uid, title, version, game in records:
        renderer = classify(uid, title)
        if renderer:
            return renderer, uid, title, version, game
    raise ValueError('no Sodium, Embeddium or Celeritas metadata found')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('target', choices=targets())
    parser.add_argument('jar', type=Path)
    args = parser.parse_args()
    try:
        renderer, uid, title, version, game = inspect(args.jar, targets()[args.target].loader)
    except (ValueError, KeyError, OSError, zipfile.BadZipFile) as exc:
        parser.error(str(exc))
    print(f'{title} [{uid}] {version}; declared Minecraft constraint: {game}')
    if args.target not in MATRIX[renderer]:
        parser.error(f'{renderer} on {args.target} is outside the tracked test matrix')
    print('Tracked test pair only. Check the declared game range, then run docs/RENDERERS.md.')
    print('This is not a version resolver or a client launch.')


if __name__ == '__main__':
    main()
