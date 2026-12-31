"""Assemble an unsigned Play bundle with 16 KB compatible FFmpeg dependencies."""
from contextlib import redirect_stdout
from copy import copy
from io import BytesIO, StringIO
from pathlib import Path
from runpy import run_path
from sys import argv
from zipfile import ZipFile, ZIP_DEFLATED

check_native = run_path(str(Path(__file__).with_name('check-play.py')))['check_native']
ARM = 'base/lib/arm64-v8a/'
FFMPEG = ARM + 'libffmpeg.zip.so'
NAMES = {'lib' + n + '.so' for n in ('webp', 'webpdecoder', 'webpdemux', 'webpmux', 'sharpyuv')}

def rebuild(data, folder):
    replacements = {'usr/lib/' + n: (folder / n).read_bytes() for n in NAMES}
    for name, binary in replacements.items():
        if binary[:4] != b'\x7fELF' or binary[18:20] != b'\xb7\0':
            raise ValueError('Expected an arm64 ELF for ' + name)
        check_native(name, binary)
    stream = BytesIO()
    with ZipFile(BytesIO(data)) as source, ZipFile(stream, 'w') as dest:
        for entry in source.infolist():
            blob = replacements.pop(entry.filename, None)
            dest.writestr(copy(entry), source.read(entry) if blob is None else blob)
    if replacements:
        raise ValueError('FFmpeg layout changed: ' + str(list(replacements)))
    return stream.getvalue()

def verify(path):
    count = 0
    with ZipFile(path) as bundle:
        if bundle.testzip() is not None or FFMPEG not in bundle.namelist():
            raise ValueError('Missing or corrupt FFmpeg bundle')
        for name in bundle.namelist():
            if not name.startswith(ARM) or not name.endswith('.so'):
                continue
            blob = bundle.read(name)
            if blob.startswith(b'PK'):
                with ZipFile(BytesIO(blob)) as nested:
                    for item in nested.infolist():
                        data = nested.read(item)
                        if data.startswith(b'\x7fELF'):
                            with redirect_stdout(StringIO()):
                                check_native(name + '/' + item.filename, data)
                            count += 1
            elif blob.startswith(b'\x7fELF'):
                check_native(name, blob)
            else:
                raise ValueError('Unexpected arm64 payload: ' + name)
    if not count:
        raise ValueError('No nested libraries checked')
    print('Verified', count, 'nested ELF files for 16 KB page alignment')

def assemble(original, folder, output):
    if original.resolve() == output.resolve():
        raise ValueError('Provide a separate output file')
    with ZipFile(original) as source, ZipFile(output, 'w') as dest:
        for entry in source.infolist():
            if entry.filename.upper().startswith('META-INF/') and entry.filename.upper().endswith(('.SF','.RSA','.DSA','.EC')):
                raise ValueError('Expected unsigned input')
            data = source.read(entry)
            if entry.filename == FFMPEG:
                data = rebuild(data, folder)
            dest.writestr(copy(entry), data)
        for notice in ('COPYING', 'PATENTS'):
            dest.writestr('base/root/META-INF/libwebp/' + notice, (folder / notice).read_bytes(), ZIP_DEFLATED)
    verify(output)

if __name__ == '__main__':
    if len(argv) == 2:
        verify(argv[1])
    else:
        assemble(*map(Path, argv[1:]))
