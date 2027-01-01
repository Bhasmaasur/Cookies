#!/usr/bin/env bash
# Builds the FFmpeg and FFprobe that join, cut and convert what "Download from a link" saves.
#
#   ANDROID_NDK=… bash tools/build-ffmpeg.sh arm64-v8a OUT     (or armeabi-v7a; x86_64 is for test phones)
#
# Only what Cookies uses is in it: the formats videos, music, covers and subtitles on the web come in. The hundreds of rare
# ones FFmpeg can also read are where most of its security problems are found, so they're left out, and nothing can turn
# them on again. Every source is pinned to one commit or checksum. When a new FFmpeg 7.1 comes out, change it here, build,
# copy OUT into app/src/main/jniLibs/<cpu>, and update licenses/THIRD_PARTY.md.
set -euo pipefail
abi=$1; out=$(mkdir -p "$2" && cd "$2" && pwd); here=$(cd "$(dirname "$0")" && pwd)
ndk=${ANDROID_NDK:?}; api=29; jobs=$(nproc)
bin=$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin
case $abi in
  arm64-v8a)   arch=aarch64; cpu=armv8-a; triple=aarch64-linux-android; cc=$triple; ssl=android-arm64; vpx=arm64-android-gcc; extra='-mbranch-protection=standard' ;;
  armeabi-v7a) arch=arm; cpu=armv7-a; triple=arm-linux-androideabi; cc=armv7a-linux-androideabi; ssl=android-arm; vpx='armv7-android-gcc --disable-neon-asm'; extra='-mfpu=neon -mthumb' ;;
  x86_64)      arch=x86_64; cpu=x86-64; triple=x86_64-linux-android; cc=$triple; ssl=android-x86_64; vpx=x86_64-android-gcc; extra='' ;;
  *) echo "Which phone? arm64-v8a, armeabi-v7a or x86_64"; exit 1 ;;
esac
work=$(mktemp -d); trap 'rm -rf -- "$work"' EXIT
dep=$work/dep; mkdir -p "$dep/lib/pkgconfig"
export CC=$bin/$cc$api-clang CXX=$bin/$cc$api-clang++ AR=$bin/llvm-ar RANLIB=$bin/llvm-ranlib NM=$bin/llvm-nm STRIP=$bin/llvm-strip
export PKG_CONFIG_LIBDIR=$dep/lib/pkgconfig PKG_CONFIG_PATH='' SOURCE_DATE_EPOCH=1700000000
safe="-O2 -fPIC -fstack-protector-strong -D_FORTIFY_SOURCE=2 -ffile-prefix-map=$work=. $extra"
link='-Wl,-z,relro,-z,now -Wl,-z,max-page-size=16384 -Wl,--build-id=none'

get() { # a name, where it is, its tag and the commit that must be
  git init -q "$work/$1" && git -C "$work/$1" fetch -q --depth 1 "$2" "$3"
  test "$(git -C "$work/$1" rev-parse 'FETCH_HEAD^{commit}')" = "$4" || { echo "$1 isn't what it was"; exit 1; }
  git -C "$work/$1" checkout -q FETCH_HEAD
}
get ffmpeg  https://github.com/FFmpeg/FFmpeg refs/tags/n7.1.6 bfc1195a2bc9b3d88cd4d1fddfb23193a6ef08ee
get openssl https://github.com/openssl/openssl refs/tags/openssl-3.5.10 938b2b47eb2a7c2d12fd0f23aa14b560249883ca
get libxml2 https://github.com/GNOME/libxml2 refs/tags/v2.15.4 96498992efa48d52b0e8b83058bd88dbdaf153c1
get dav1d   https://github.com/videolan/dav1d refs/tags/1.6.0 fea5342874fecce9020b0580073962b1e4999b15
get libvpx  https://github.com/webmproject/libvpx refs/tags/v1.17.0 6df3ec34557879fff673706f4a1d9fbd0f3a6f0e
get opus    https://github.com/xiph/opus refs/tags/v1.6.1 22244de5a79bd1d6d623c32e72bf1954b56235be
get x264    https://code.videolan.org/videolan/x264.git b35605ace3ddf7c1a5d67a2eb553f034aef41d55 b35605ace3ddf7c1a5d67a2eb553f034aef41d55
curl -fsSL -o "$work/lame.tar.gz" https://downloads.sourceforge.net/project/lame/lame/3.100/lame-3.100.tar.gz
echo "ddfe36cab873794038ae2c1210557ad34857a4b6bdc515785d1da9e175b1da1e  $work/lame.tar.gz" | sha256sum -c -
mkdir "$work/lame" && tar -xzf "$work/lame.tar.gz" -C "$work/lame" --strip-components=1

say() { echo; echo "== $*"; }
quiet() { "$@" > "$work/log" 2>&1 || { tail -60 "$work/log"; tail -40 "$work/dav1d/out/meson-logs/meson-log.txt" 2>/dev/null; exit 1; }; }
with_cmake() { # a source and its settings
  local src=$1; shift
  quiet cmake -S "$src" -B "$src/out" -G Ninja -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-$api -DCMAKE_BUILD_TYPE=Release -DCMAKE_C_FLAGS="$safe" \
    -DCMAKE_INSTALL_PREFIX="$dep" -DCMAKE_INSTALL_LIBDIR=lib -DBUILD_SHARED_LIBS=OFF "$@"
  quiet cmake --build "$src/out" -j "$jobs"; quiet cmake --install "$src/out"
}

say OpenSSL
( cd "$work/openssl" && export ANDROID_NDK_ROOT=$ndk PATH="$bin:$PATH" && unset CC CXX AR RANLIB NM STRIP
  quiet ./Configure $ssl -D__ANDROID_API__=$api $safe no-shared no-apps no-tests no-docs no-module no-engine no-legacy no-dso \
    no-comp no-ssl3 no-dtls no-srp no-psk no-cms no-ocsp no-ts no-cmp no-idea no-seed no-rc2 no-rc4 no-rc5 no-md4 no-mdc2 no-whirlpool \
    no-ct no-quic --prefix="$dep" --libdir=lib --openssldir=/system/etc/security
  quiet make -j "$jobs" build_libs; quiet make install_dev )
say libxml2
with_cmake "$work/libxml2" -DLIBXML2_WITH_PROGRAMS=OFF -DLIBXML2_WITH_TESTS=OFF -DLIBXML2_WITH_PYTHON=OFF -DLIBXML2_WITH_ICONV=OFF \
  -DLIBXML2_WITH_ZLIB=OFF -DLIBXML2_WITH_MODULES=OFF -DLIBXML2_WITH_CATALOG=OFF -DLIBXML2_WITH_HTML=OFF -DLIBXML2_WITH_C14N=OFF \
  -DLIBXML2_WITH_DEBUG=OFF -DLIBXML2_WITH_SCHEMAS=OFF -DLIBXML2_WITH_SCHEMATRON=OFF -DLIBXML2_WITH_RELAXNG=OFF -DLIBXML2_WITH_XINCLUDE=OFF \
  -DLIBXML2_WITH_XPTR=OFF -DLIBXML2_WITH_XPATH=OFF -DLIBXML2_WITH_READER=OFF -DLIBXML2_WITH_WRITER=OFF -DLIBXML2_WITH_VALID=OFF \
  -DLIBXML2_WITH_REGEXPS=OFF -DLIBXML2_WITH_PATTERN=OFF
say Opus
with_cmake "$work/opus" -DOPUS_BUILD_TESTING=OFF -DOPUS_BUILD_PROGRAMS=OFF
say dav1d
cat > "$work/cross" <<END
[binaries]
c = '$CC'
ar = '$AR'
strip = '$STRIP'
pkg-config = 'pkg-config'
nasm = 'nasm'
[built-in options]
c_args = [$(printf "'%s'," $safe)]
[host_machine]
system = 'android'
cpu_family = '$arch'
cpu = '$arch'
endian = 'little'
END
quiet meson setup "$work/dav1d/out" "$work/dav1d" --cross-file "$work/cross" --prefix "$dep" --libdir lib --buildtype release \
  -Ddefault_library=static -Denable_tools=false -Denable_tests=false
quiet ninja -C "$work/dav1d/out" install
say libvpx
( cd "$work/libvpx" && export LD=$CC AS=$([[ $arch == x86_64 ]] && echo nasm || echo "$CC")
  quiet ./configure --target=$vpx --prefix="$dep" --enable-static --disable-shared --enable-pic --enable-vp9-highbitdepth \
    --disable-examples --disable-tools --disable-docs --disable-unit-tests --disable-webm-io --disable-libyuv \
    --disable-vp8-decoder --disable-vp9-decoder --extra-cflags="$safe"
  quiet make -j "$jobs"; quiet make install )
say x264
# On 32-bit ARM it asks the processor for a counter to choose between two ways that are as good: a phone that runs ARM apps
# on another processor stops the program for that.
grep -q 'x264_cpu_fast_neon_mrc_test() ? X264_CPU_FAST_NEON_MRC : 0' "$work/x264/common/cpu.c"
sed -i 's/x264_cpu_fast_neon_mrc_test() ? X264_CPU_FAST_NEON_MRC : 0/0/' "$work/x264/common/cpu.c"
( cd "$work/x264" && export AS=$([[ $arch == x86_64 ]] && echo nasm || echo "$CC")
  quiet ./configure --host=$triple --prefix="$dep" --enable-static --enable-pic --disable-cli --disable-opencl --extra-cflags="$safe"
  quiet make -j "$jobs"; quiet make install )
say LAME
( cd "$work/lame"
  CFLAGS="$safe" quiet ./configure --host=${triple/-android*/-gnu} --prefix="$dep" --enable-static --disable-shared --disable-frontend --disable-decoder --with-pic
  quiet make -j "$jobs"; quiet make install )

say FFmpeg
list() { tr -s ' \n' ',' | sed 's/^,//; s/,$//'; }
demuxers=$(list <<< "aac ac3 aiff amr amrnb amrwb apng asf ass av1 avi caf concat dash dts eac3 ffmetadata flac flv gif h264 hevc hls
  image2 image2pipe image_bmp_pipe image_jpeg_pipe image_png_pipe image_webp_pipe ivf live_flv loas lrc m4v matroska mjpeg mov mp3
  mpegps mpegts mpegvideo obu ogg srt vc1 w64 wav webvtt")
decoders=$(list <<< "h264 hevc libdav1d vp8 vp9 mpeg1video mpeg2video mpeg4 h263 h263p flv vp6 vp6a vp6f theora msmpeg4v1 msmpeg4v2 msmpeg4v3
  wmv1 wmv2 wmv3 vc1 mjpeg png apng gif webp bmp
  aac aac_latm mp2 mp2float mp3 mp3float opus vorbis flac alac ac3 eac3 dca amrnb amrwb wmav1 wmav2 wmapro
  pcm_s8 pcm_u8 pcm_s16le pcm_s16be pcm_s24le pcm_s24be pcm_s32le pcm_s32be pcm_f32le pcm_f32be pcm_f64le pcm_alaw pcm_mulaw adpcm_ms adpcm_ima_wav adpcm_swf
  ass ssa srt subrip webvtt movtext")
encoders=$(list <<< "libx264 libvpx_vp8 libvpx_vp9 flv h263 mpeg1video mpeg4 msmpeg4v3 wmv2 gif mjpeg png wrapped_avframe
  aac ac3 flac mp2 wmav2 libmp3lame libopus pcm_s16le pcm_s24le ass ssa srt subrip webvtt movtext")
muxers=$(list <<< "ac3 adts asf ass avi ffmetadata flac flv gif h264 hevc image2 image2pipe ipod latm lrc matroska matroska_audio mjpeg mov mp2 mp3 mp4
  mpeg1system mpegts null oga ogg ogv opus pcm_s16le srt tg2 tgp wav webm webvtt")
filters=$(list <<< "aformat anull aresample asetnsamples asetpts asettb asplit atrim concat copy crop format fps hflip null overlay pad
  palettegen paletteuse rotate scale setdar setpts setsar settb split transpose trim vflip volume")
parsers=$(list <<< "aac aac_latm ac3 amr av1 bmp dca flac gif h263 h264 hevc mjpeg mpeg4video mpegaudio mpegvideo opus png vc1 vorbis vp3 vp8 vp9 webp")
bsfs=$(list <<< "aac_adtstoasc av1_frame_merge av1_frame_split av1_metadata dca_core dump_extradata eac3_core extract_extradata filter_units
  h264_metadata h264_mp4toannexb h264_redundant_pps hevc_metadata hevc_mp4toannexb mjpeg2jpeg mov2textsub mpeg4_unpack_bframes null opus_metadata pcm_rechunk
  remove_extradata setts text2movsub vp9_metadata vp9_raw_reorder vp9_superframe vp9_superframe_split")
protocols=$(list <<< "crypto data fd file hls http httpproxy https pipe tcp tls rtmp rtmps rtmpt rtmpts")
cd "$work/ffmpeg"
git apply "$here/ffmpeg-certificates.patch"
echo 'n7.1.6' > VERSION
./configure --enable-cross-compile --target-os=android --arch=$arch --cpu=$cpu --cc="$CC" --cxx="$CXX" --ar="$AR" --ranlib="$RANLIB" --nm="$NM" --strip="$STRIP" \
  --pkg-config=pkg-config --pkg-config-flags=--static --prefix=/ffmpeg --enable-shared --disable-static --enable-pic \
  --extra-cflags="$safe -I$dep/include" --extra-ldflags="$link -Wl,--exclude-libs,ALL -L$dep/lib" --extra-ldexeflags=-pie \
  --enable-gpl --enable-version3 --disable-autodetect --disable-everything --disable-doc --disable-debug --disable-ffplay --disable-avdevice --disable-postproc --disable-symver \
  --enable-zlib --enable-openssl --enable-libxml2 --enable-libdav1d --enable-libvpx --enable-libopus --enable-libx264 --enable-libmp3lame \
  --enable-demuxer="$demuxers" --enable-decoder="$decoders" --enable-encoder="$encoders" --enable-muxer="$muxers" \
  --enable-filter="$filters" --enable-parser="$parsers" --enable-bsf="$bsfs" --enable-protocol="$protocols" \
  $([[ $arch == x86_64 ]] && echo --x86asmexe=nasm) > "$work/conf" 2>&1 || { tail -40 "$work/conf"; tail -40 ffbuild/config.log; exit 1; }
if grep -i 'did not match' "$work/conf"; then exit 1; fi
sed -n '/^Enabled decoders/,$p' "$work/conf"
quiet make -j "$jobs"
quiet make install DESTDIR="$work/done"
for n in avutil swresample swscale avcodec avformat avfilter; do cp -L "$work/done/ffmpeg/lib/lib$n.so" "$out/"; done
# Android only unpacks files called lib….so.
cp "$work/done/ffmpeg/bin/ffmpeg" "$out/libffmpeg.so"; cp "$work/done/ffmpeg/bin/ffprobe" "$out/libffprobe.so"
"$STRIP" --strip-unneeded "$out"/*.so

say "What came out"
for f in "$out"/*.so; do
  # Newer phones read memory 16 KB at a time.
  "$bin/llvm-readelf" -lW "$f" | awk '$1=="LOAD" && strtonum($NF) < 16384 {bad=1} END {exit bad}' || { echo "$f isn't ready for 16 KB pages"; exit 1; }
  # Nothing but its own parts and what every phone has.
  "$bin/llvm-readelf" -d "$f" | sed -n 's/.*NEEDED.*\[\(.*\)\]/\1/p' | grep -v -x -E 'lib(avutil|swresample|swscale|avcodec|avformat|avfilter|c|m|dl|z|log|android)\.so' && { echo "$f needs something else"; exit 1; } || true
done
(cd "$out" && ls -l ./*.so && sha256sum ./*.so)
