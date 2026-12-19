"""Reject missing, empty, wrong-format or wrong-architecture native payloads."""
import argparse
from pathlib import Path
import struct
import sys
import zipfile

root=Path(__file__).resolve().parents[1]
platforms=dict(line.split('=',1) for line in (root/'platforms.properties').read_text().splitlines() if line and not line.startswith('#'))
if not __debug__:
    sys.exit("Run without -O to enable validation")
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('jar')
parser.add_argument('--local-platform', choices=platforms)
args = parser.parse_args()
if args.local_platform:
    platforms = {args.local_platform: platforms[args.local_platform]}
with zipfile.ZipFile(args.jar) as jar:
    expected={f'natives/{platform}/{filename}' for platform,filename in platforms.items()}
    files=[name for name in jar.namelist() if name.startswith('natives/') and not name.endswith('/')]
    assert set(files)==expected and len(files)==len(expected)==(1 if args.local_platform else 6), 'missing, stale or duplicate native payload'
    assert jar.read('META-INF/ember-sdl/platforms.properties')==(root/'platforms.properties').read_bytes()
    for platform, filename in platforms.items():
        data=jar.read(f'natives/{platform}/{filename}')
        assert len(data)>=4096, f'{platform}: empty/truncated binary'
        arm=platform.endswith('-arm64')
        if platform.startswith('windows-'):
            assert data[:2]==b'MZ', f'{platform}: not PE'
            offset=struct.unpack_from('<I',data,0x3c)[0]
            assert data[offset:offset+4]==b'PE\0\0', f'{platform}: invalid PE signature'
            assert struct.unpack_from('<H',data,offset+4)[0]==(0xaa64 if arm else 0x8664), f'{platform}: wrong CPU'
        elif platform.startswith('macos-'):
            assert data[:4]==b'\xcf\xfa\xed\xfe', f'{platform}: not thin 64-bit Mach-O'
            assert struct.unpack_from('<I',data,4)[0]==(0x100000c if arm else 0x1000007), f'{platform}: wrong CPU'
        else:
            assert data[:6]==b'\x7fELF\x02\x01', f'{platform}: not little-endian ELF64'
            assert struct.unpack_from('<H',data,18)[0]==(183 if arm else 62), f'{platform}: wrong CPU'
        print(f'OK {platform}: {len(data)} bytes')
    if 'fabric.mod.json' not in jar.namelist() and 'META-INF/services/cpw.mods.modlauncher.api.ITransformationService' not in jar.namelist():
        assert jar.getinfo('META-INF/sdlbackport/companion.jar')
print('PASS', 'local' if args.local_platform else 'unified', 'payload inventory and native formats (not runtime validation)')
