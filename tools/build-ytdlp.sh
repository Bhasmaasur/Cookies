#!/usr/bin/env bash
# Build app/src/main/res/raw/ytdlp from source, for stores that don't accept the ready-made release file.
#
#   bash tools/build-ytdlp.sh YT_DLP_SOURCE EJS_SOURCE [OUTPUT]
#
# YT_DLP_SOURCE  a checkout of https://github.com/yt-dlp/yt-dlp at the tag in licenses/THIRD_PARTY.md
# EJS_SOURCE     a checkout of https://github.com/yt-dlp/ejs at the EJS_VERSION in yt-dlp's Makefile
# Needs bash, make, zip, Python 3.10 or newer, and Node.js 20 or newer with npm.
set -euo pipefail

project="$(cd "$(dirname "$0")/.." && pwd)"
ytdlp="$(cd "${1:?yt-dlp source folder}" && pwd)"
ejs="$(cd "${2:?ejs source folder}" && pwd)"
out="${3:-$project/app/src/main/res/raw/ytdlp}"
version="$(sed -n 's/^EJS_VERSION = //p' "$ytdlp/Makefile")"
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || { echo "No EJS_VERSION in yt-dlp's Makefile" >&2; exit 1; }

# The YouTube helper scripts: Meriyah and astring, bundled by esbuild from the locked npm versions.
(
  cd "$ejs"
  npm ci --no-audit --no-fund
  EJS_BUILD_SKIP_INSTALL=1 EJS_BUILD_BUNDLER=node python3 hatch_build.py
)

# yt-dlp's Makefile downloads a finished copy of that package unless this marker says it's in place.
rm -rf "$ytdlp/yt_dlp_ejs" "$ytdlp/yt-dlp" "$ytdlp/yt-dlp.zip" "$ytdlp/zip" "$ytdlp"/.ejs-*
cp -R "$ejs/yt_dlp_ejs" "$ytdlp/yt_dlp_ejs"
for part in core lib; do
  cp "$ejs/dist/yt.solver.$part.min.js" "$ytdlp/yt_dlp_ejs/yt/solver/$part.min.js"
done
cat > "$ytdlp/yt_dlp_ejs/_version.py" <<PY
__version__ = version = '$version'
__version_tuple__ = version_tuple = (${version//./, })
__commit_id__ = commit_id = None
PY
touch "$ytdlp/.ejs-$version"
make -C "$ytdlp" lazy-extractors yt-dlp-extra PYTHON="/usr/bin/env python3"

python3 -I - "$ytdlp/yt-dlp" <<'PY'
import sys, zipfile
names = set(zipfile.ZipFile(sys.argv[1]).namelist())
need = {"__main__.py", "yt_dlp/__init__.py", "yt_dlp/extractor/lazy_extractors.py",
        "yt_dlp_ejs/yt/solver/core.min.js", "yt_dlp_ejs/yt/solver/lib.min.js"}
sys.exit("Missing from the build: " + ", ".join(sorted(need - names)) if need - names else 0)
PY
mkdir -p "$(dirname "$out")"
cp "$ytdlp/yt-dlp" "$out"
chmod 644 "$out"
echo "Built yt-dlp from source: $out"
