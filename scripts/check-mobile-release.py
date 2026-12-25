"""Check release archive integrity and the intended iPhone and simulator targets."""
from pathlib import Path
import hashlib
import json
import os
import plistlib
import re
import struct
import subprocess
import sys
import zipfile

root = Path(__file__).resolve().parents[1]
folder = root / 'downloads' / sys.argv[1]
bundle = 'app.cambuzz.campus'
files = {'CamBuzz.apk', 'CamBuzz-unsigned.ipa', 'CamBuzz-Simulator.zip'}
hashes = dict(line.split()[::-1] for line in (folder / 'SHA256SUMS').read_text().splitlines())
assert set(hashes) == files
for file in files:
    archive = folder / file
    assert hashlib.sha256(archive.read_bytes()).hexdigest() == hashes[file]
    with zipfile.ZipFile(archive) as z:
        assert z.testzip() is None
        assert not any(Path(n).is_absolute() or '..' in Path(n).parts or
            n.endswith(('.p12','.jks','.mobileprovision','.keystore','.p8')) for n in z.namelist())
        if file.endswith('.apk'):
            assert z.read('classes.dex').startswith(b'dex\n')
            assert b'app/cambuzz/campus/Launcher' in z.read('classes.dex')
            if os.getenv('APKSIGNER'):
                certs = subprocess.check_output([os.environ['APKSIGNER'], 'verify', '--print-certs', archive], text=True)
                digest = re.search('certificate SHA-256 digest: ([a-f0-9]{64})', certs)[1]
                target = json.loads((root / 'static/.well-known/assetlinks.json').read_text())[0]['target']
                assert target['package_name'] == bundle
                assert bytes.fromhex(digest).hex(':').upper() in target['sha256_cert_fingerprints']
                print('PASS APK signing and domain association')
        else:
            device = file.endswith('.ipa')
            prefix = ('Payload/' if device else '') + 'CamBuzz.app/'
            info = plistlib.loads(z.read(prefix + 'Info.plist'))
            assert info['CFBundleIdentifier'] == bundle
            assert 'v' + info['CFBundleShortVersionString'] == folder.name
            name = prefix + info['CFBundleExecutable']
            assert (z.getinfo(name).external_attr >> 16) & 0o111
            code = z.read(name)
            magic, cpu, _, kind, count = struct.unpack_from('<5I', code)
            assert magic == 0xfeedfacf and kind == 2 and cpu == 0x100000c
            offset, platform, signed = 32, None, False
            for _ in range(count):
                cmd, size = struct.unpack_from('<II', code, offset)
                if cmd == 0x32:
                    platform = struct.unpack_from('<I', code, offset + 8)[0]
                if cmd == 0x1d:
                    signed = True
                offset += size
            assert platform == (2 if device else 7)
            assert signed != device
        print('PASS', file)
