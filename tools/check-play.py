"""Validate a release bundle before sending it to the owner for signing."""
from io import BytesIO
from pathlib import Path
from sys import argv
import struct
from xml.etree import ElementTree
from zipfile import ZipFile

def check(condition, message):
    if not condition:
        raise SystemExit(message)

def check_native(name, data):
    # Python's parts come as an archive with a .so name: each library in it counts too.
    if data.startswith(b"PK"):
        with ZipFile(BytesIO(data)) as nested:
            parts = [(n, nested.read(n)) for n in nested.namelist()]
        parts = [(n, d) for n, d in parts if d.startswith(b"\x7fELF")]
        check(parts, f"No libraries in {name}")
        for part, blob in parts:
            check_native(f"{name}/{part}", blob)
        return
    if not data.startswith(b"\x7fELF"):
        print("Non-ELF resource:", name)
        return
    check(data[4:6] == b"\x02\x01", f"Expected 64-bit little-endian ELF in {name}")
    offset, = struct.unpack_from("<Q", data, 32)
    stride, count = struct.unpack_from("<HH", data, 54)
    loads = [offset + i * stride for i in range(count)
             if struct.unpack_from("<I", data, offset + i * stride)[0] == 1]
    check(loads, f"No load segments in {name}")
    for pos in loads:
        alignment, = struct.unpack_from("<Q", data, pos + 48)
        start, address = struct.unpack_from("<QQ", data, pos + 8)
        check(alignment >= 16384 and (address - start) % 16384 == 0,
              f"{name} needs rebuilding for 16 KB pages (alignment {alignment})")
    print("16 KB ELF check passed:", name)

def main(file):
    android = "{http://schemas.android.com/apk/res/android}"
    manifests = []
    for folder in ("packaged_manifests", "merged_manifests", "merged_manifest"):
        manifests = list(Path("app/build/intermediates", folder, "release").rglob("AndroidManifest.xml"))
        if manifests:
            break
    check(len(manifests) == 1, f"Expected a single merged release manifest, found {manifests}")
    manifest = ElementTree.parse(manifests[0]).getroot()
    package = "io.github.bhasmaasur.cookies.browser.play"
    check(manifest.get("package") == package, "Incorrect Play application ID")
    check(int(manifest.find("uses-sdk").get(android + "targetSdkVersion")) >= 36, "Old Android target")
    check(manifest.find("application").get(android + "debuggable") != "true", "Debug build")
    with ZipFile(file) as bundle:
        check(bundle.testzip() is None, "Corrupt bundle")
        check("BundleConfig.pb" in bundle.namelist(), "Missing bundle configuration")
        encoded = bundle.read("base/manifest/AndroidManifest.xml")
        check(package.encode() in encoded, "Bundle has wrong package")
        for forbidden in ["REQUEST_INSTALL_PACKAGES", "UpdateFileProvider"]:
            check(forbidden.encode() not in encoded, "Updater remains in bundle: " + forbidden)
        # Other people's code under the GPL can't share an app with Google's closed update library.
        for dex in (n for n in bundle.namelist() if n.startswith("base/dex/")):
            check(b"Lcom/yausername/" not in bundle.read(dex), "youtubedl-android's own code is in " + dex)
        libs = [n for n in bundle.namelist() if n.startswith("base/lib/arm64-v8a/") and n.endswith(".so")]
        check(libs, "Missing arm64 libraries")
        for part in ("libffmpeg.so", "libffprobe.so", "libavcodec.so", "libpython.so"):
            check("base/lib/arm64-v8a/" + part in libs, "Missing " + part)
        for lib in libs:
            check_native(lib, bundle.read(lib))
    print("PASS Play package, Android target, update restrictions and native alignment")

if __name__ == "__main__":
    main(argv[1])
