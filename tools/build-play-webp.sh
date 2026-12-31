#!/usr/bin/env bash
# Rebuild only the five misaligned arm64 dependencies of FFmpeg.
set -euo pipefail
out="$PWD/play-webp"
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
ndk="$ANDROID_HOME/ndk/27.2.12479018"
if [[ ! -f "$ndk/build/cmake/android.toolchain.cmake" ]]; then
    "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "ndk;27.2.12479018"
fi
git clone --depth 1 --branch v1.6.0 https://github.com/webmproject/libwebp.git "$tmp/src"
test "$(git -C "$tmp/src" rev-parse HEAD)" = 4fa21912338357f89e4fd51cf2368325b59e9bd9
cmake -S "$tmp/src" -B "$tmp/build" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 \
    -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_SHARED_LINKER_FLAGS="-Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384" \
    -DCMAKE_PLATFORM_NO_VERSIONED_SONAME=ON -DBUILD_SHARED_LIBS=ON \
    -DWEBP_BUILD_ANIM_UTILS=OFF -DWEBP_BUILD_CWEBP=OFF -DWEBP_BUILD_DWEBP=OFF \
    -DWEBP_BUILD_GIF2WEBP=OFF -DWEBP_BUILD_IMG2WEBP=OFF -DWEBP_BUILD_VWEBP=OFF \
    -DWEBP_BUILD_WEBPINFO=OFF -DWEBP_BUILD_WEBPMUX=OFF -DWEBP_BUILD_EXTRAS=OFF
cmake --build "$tmp/build" -j 3 --target sharpyuv webp webpdecoder webpdemux libwebpmux
mkdir -p "$out"
for lib in lib{webp,webpdecoder,webpdemux,webpmux,sharpyuv}.so; do
    cp -L "$tmp/build/$lib" "$out/$lib"
    readelf -d "$out/$lib" | grep -F "Library soname: [$lib]"
    readelf -lW "$out/$lib" | grep LOAD
done
cp "$tmp/src/COPYING" "$tmp/src/PATENTS" "$out/"
