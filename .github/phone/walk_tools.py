# The download tools as the app runs them: with its own Python, its yt-dlp and its FFmpeg, and the options the app gives.
from common import *
import media,shlex
from tools_matrix import matrix
media.make(); media.secure(); adb('push','site/m','/data/local/tmp/',t=300)
fresh(); H='http://10.0.2.2:8000/m/'
# The engine unpacks itself when the first link is read.
sh(f"am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT '{H}film.html' -p {P}"); time.sleep(40); shot('link'); say(texts()[:40])
B=f'/data/data/{P}/no_backup/youtubedl-android'; say(sh(f'ls -la {B} {B}/packages; du -sh {B}/packages/*'))
N=sh(f"dirname $(pm path {P} | head -1 | cut -d: -f2)").strip()+'/lib/x86_64'; say(sh(f'ls -la {N}'))
old='libffmpeg.zip.so' in sh(f'ls {N}'); say('the old FFmpeg' if old else 'the new FFmpeg')
Y=f'{B}/packages/python/usr'; L=f'{Y}/lib:'+(f'{B}/packages/ffmpeg/usr/lib' if old else N)
E=f'LD_LIBRARY_PATH={L} SSL_CERT_FILE={Y}/etc/tls/cert.pem PATH=$PATH:{N} PYTHONHOME={Y} HOME={Y} TMPDIR=/data/local/tmp PYTHONDONTWRITEBYTECODE=1 PYTHONUTF8=1'
adb('push','app/src/main/res/raw/ytdlp','/data/local/tmp/ytdlp')
COMMON='--ignore-config --no-warnings --newline --no-mtime --continue --no-playlist --playlist-items 1 --windows-filenames --concurrent-fragments 4 --http-chunk-size 10M --retries 3 --fragment-retries 3'
VIDEO='-f bv*+ba/b -S res,fps,vcodec:h264,acodec:aac --merge-output-format mp4'
def music(k,f='ba/b'): return f'-f {f} -x --audio-format {k} --audio-quality 0'
COVER='--embed-metadata --embed-thumbnail --convert-thumbnails jpg'; SUBS='--write-subs --write-auto-subs --sub-langs en,en-orig,en-US,en-GB,en-IN --convert-subs srt --sleep-subtitles 1'
CUT='--download-sections *3-8 --force-keyframes-at-cuts'
GIF='-f b[ext=mp4]/bv*[ext=mp4]/b/bv* --recode-video gif --max-filesize 80M --postprocessor-args'; GA='VideoConvertor+ffmpeg_o:-filter_threads 1 -an -t 30 -vf fps=12,scale=480:480:force_original_aspect_ratio=decrease:flags=lanczos,split[a][b];[a]palettegen=stats_mode=single[p];[b][p]paletteuse=new=1:dither=bayer -loop 0'
A='https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8'
jobs=[('film',H+'film.html',f'{VIDEO} {COVER} {SUBS} --embed-subs'),('film-subtitles-beside',H+'film.html',f'{VIDEO} --embed-metadata {SUBS}'),
 ('mp3',H+'film.html',f'{music("mp3")} {COVER}'),('m4a',H+'film.html',f'{music("m4a","ba[ext=m4a]/ba/b")} {COVER}'),('opus',H+'film.html',f'{music("opus","ba[acodec^=opus]/ba/b")} {COVER}'),('wav',H+'film.html',f'{music("wav")} --embed-metadata'),
 ('gif',H+'whole.mp4',GIF),('cut-hls',H+'film.html',f'{VIDEO} --embed-metadata {CUT}'),('cut-file',H+'whole.mp4',f'{VIDEO} --embed-metadata {CUT}'),('cut-dash',H+'dash/m.mpd',f'{VIDEO} {CUT}'),
 ('dash',H+'dash/m.mpd',VIDEO),('dash-vp9',H+'dash9/m.mpd',VIDEO),('parts-left-out',H+'file.html',f'{VIDEO} --embed-metadata --remove-chapters Ad'),
 ('cut-https',A,f'-f bv*[height<=540]+ba/b -S res,fps,vcodec:h264,acodec:aac --merge-output-format mp4 --download-sections *3-8 --force-keyframes-at-cuts'),
 ('cut-https-dash','https://storage.googleapis.com/shaka-demo-assets/angel-one/dash.mpd','-f bv*[height<=480]+ba/b -S res,fps,vcodec:h264,acodec:aac --merge-output-format mp4 --download-sections *3-8 --force-keyframes-at-cuts')]
bad=[]; os.makedirs('made/engine',exist_ok=True)
for n,u,a in jobs:
    d=f'/data/local/tmp/e/{n}'; a=a.split(' ')+([GA] if n=='gif' else [])
    c=f'mkdir -p {d}; cd {d}; {E} {N}/libpython.so /data/local/tmp/ytdlp --ffmpeg-location {N}/libffmpeg.so {COMMON} -o {d}/%\\(title\\).150B.%\\(ext\\)s '+' '.join(shlex.quote(x) for x in a)+f' {shlex.quote(u)} 2>&1; echo EXIT $?'
    out=sh(c,400); files=[f for f in sh(f'ls -1 {d}').splitlines() if f]; adb('pull',d,'made/engine/',t=200)
    r=[(f,media.probe(f'made/engine/{n}/{f}'),media.plays(f'made/engine/{n}/{f}') if not f.endswith(('.srt','.vtt')) else '') for f in files if os.path.isfile(f'made/engine/{n}/{f}')]
    ok=out.strip().endswith('EXIT 0') and r and all(x[2] in('','plays') for x in r); say('ok ' if ok else 'NO ','engine',n,r,'' if ok else out[-1500:])
    if not ok: bad.append('engine '+n)
say('yt-dlp: not as it should be:',bad)
say('by itself: not as it should be:',matrix(say,E,f'{N}/libffmpeg.so','x86_64',adb)); done()
