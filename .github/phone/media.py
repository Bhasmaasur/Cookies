# Videos, music, covers and subtitles to try the download tools with, made on the spot. Run once, before the phone asks for them.
import subprocess,os,json
def r(c): subprocess.run(c,shell=True,check=True,stdout=subprocess.DEVNULL,stderr=subprocess.PIPE)
def make(to='site/m'):
    if os.path.exists(to+'/done'): return
    subprocess.run('command -v ffmpeg || (sudo apt-get update -q; sudo apt-get install -y -q ffmpeg)',shell=True,stdout=subprocess.DEVNULL)
    os.makedirs(to,exist_ok=True); here=os.getcwd(); os.chdir(to)
    V='-f lavfi -i testsrc2=s=640x360:r=25:d=12'; A='-f lavfi -i sine=f=440:r=44100:d=12'; F='ffmpeg -v error -y '
    r(f'{F}{V} {A} -c:v libx264 -preset veryfast -g 50 -pix_fmt yuv420p -c:a aac -b:a 128k -movflags +faststart whole.mp4')
    r(f'{F}-i whole.mp4 -an -c copy v.mp4; {F}-i whole.mp4 -vn -c copy a.m4a')
    r(f'{F}-i whole.mp4 -an -c:v libvpx-vp9 -b:v 500k -deadline realtime -cpu-used 8 -g 50 v9.webm; {F}-i whole.mp4 -an -c:v libvpx -b:v 500k -deadline realtime v8.webm')
    r(f'{F}-i whole.mp4 -vn -ar 48000 -c:a libopus -b:a 96k a.webm; {F}-i a.webm -c copy a.opus; {F}-i whole.mp4 -vn -c:a libmp3lame a.mp3; {F}-i whole.mp4 -vn -c:a libvorbis a.ogg; {F}-i whole.mp4 -vn -c:a ac3 a.ac3; {F}-i whole.mp4 -vn a.flac')
    r(f'{F}-t 3 -i whole.mp4 -an -c:v libx265 -preset ultrafast -tag:v hvc1 hevc.mp4; {F}-t 3 -i whole.mp4 -an -c:v libsvtav1 -preset 12 av1.mp4; {F}-t 3 -i whole.mp4 -c:v mpeg4 -c:a libmp3lame old.avi; {F}-t 3 -i whole.mp4 -c:v flv1 -ar 44100 -c:a libmp3lame old.flv; {F}-t 3 -i whole.mp4 -s 352x288 -c:v h263 -ar 8000 -ac 1 -c:a libopencore_amrnb old.3gp || {F}-t 3 -i whole.mp4 -s 352x288 -c:v h263 -an old.3gp; {F}-t 3 -i whole.mp4 -c:v wmv2 -c:a wmav2 old.wmv; {F}-t 3 -i whole.mp4 -c:v mpeg2video -c:a mp2 old.ts')
    r(f'{F}-i whole.mp4 -frames:v 1 cover.webp; {F}-i whole.mp4 -frames:v 1 cover.png')
    open('en.vtt','w').write('WEBVTT\n\n00:00:01.000 --> 00:00:04.000\nFirst line\n\n00:00:05.000 --> 00:00:09.000\n<i>Second</i> line\n')
    os.makedirs('hls',exist_ok=True); os.makedirs('dash',exist_ok=True); os.makedirs('dash9',exist_ok=True)
    r(f'{F}-i whole.mp4 -map 0:v -c copy -f hls -hls_time 2 -hls_playlist_type vod -hls_segment_type fmp4 -hls_fmp4_init_filename vi.mp4 -hls_segment_filename hls/v%d.m4s hls/v.m3u8')
    r(f'{F}-i whole.mp4 -map 0:a -c copy -f hls -hls_time 2 -hls_playlist_type vod -hls_segment_filename hls/a%d.ts hls/a.m3u8')
    open('hls/s.m3u8','w').write('#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:12\n#EXT-X-PLAYLIST-TYPE:VOD\n#EXTINF:12.0,\n../en.vtt\n#EXT-X-ENDLIST\n')
    open('hls/master.m3u8','w').write('#EXTM3U\n#EXT-X-VERSION:7\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="a",NAME="en",DEFAULT=YES,LANGUAGE="en",URI="a.m3u8"\n#EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="s",NAME="English",LANGUAGE="en",URI="s.m3u8"\n#EXT-X-STREAM-INF:BANDWIDTH=900000,RESOLUTION=640x360,CODECS="avc1.64001e,mp4a.40.2",AUDIO="a",SUBTITLES="s"\nv.m3u8\n')
    r(f'cd dash && {F}-i ../whole.mp4 -map 0 -c copy -f dash -seg_duration 2 -use_template 1 -use_timeline 1 m.mpd')
    r(f'cd dash9 && {F}-i ../v9.webm -i ../a.webm -map 0:v -map 1:a -c copy -f dash -dash_segment_type webm -seg_duration 2 m.mpd')
    for n,u in (('film','hls/master.m3u8'),('file','whole.mp4')):
        ld={'@context':'https://schema.org','@type':'VideoObject','name':'A test film','description':'Made for a test','thumbnailUrl':'http://10.0.2.2:8000/m/cover.webp','uploadDate':'2026-01-01','contentUrl':'http://10.0.2.2:8000/m/'+u,
            'hasPart':[{'@type':'Clip','name':a,'startOffset':s,'endOffset':e} for a,s,e in (('Start',0,4),('Ad',4,7),('End',7,12))]}
        open(n+'.html','w').write('<title>A test film</title><script type="application/ld+json">'+json.dumps(ld)+'</script>')
    # Formats that hardly anyone uses. A phone that downloads videos from the web never needs them.
    os.makedirs('rare',exist_ok=True)
    for o,n in (('-c:v magicyuv -pix_fmt yuv420p -an','magic.avi'),('-c:v cinepak -s 320x180 -an','cinepak.avi'),('-c:v ffvhuff -an','huff.mkv'),('-c:v rv20 -s 352x288 -an','real.rm'),('-c:v copy -c:a copy','box.nut'),('-c:v jpeg2000 -an','j2k.mov'),('-vn -c:a tta','sound.tta'),('-c:v prores -an','prores.mov'),('-vn -c:a g723_1 -ar 8000 -ac 1 -b:a 6300','talk.mkv'),('-c:v utvideo -an','ut.mkv'),('-frames:v 1','frame.exr'),('-frames:v 1','frame.dpx')):
        subprocess.run(f'{F}-t 2 -i whole.mp4 {o} rare/{n}',shell=True,stderr=subprocess.DEVNULL)
    r('cp rare/magic.avi rare/looks-usual.mp4')
    r('openssl req -x509 -newkey rsa:2048 -nodes -keyout ../own.key -out ../own.crt -days 20 -subj /CN=10.0.2.2 2>/dev/null')
    open('done','w').write('1'); os.chdir(here)
def secure():
    """The same files over https, with a certificate nobody vouches for."""
    import http.server as h,ssl,threading,functools
    s=h.ThreadingHTTPServer(('',8443),functools.partial(h.SimpleHTTPRequestHandler,directory='site'))
    c=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); c.load_cert_chain('site/own.crt','site/own.key'); s.socket=c.wrap_socket(s.socket,server_side=True)
    threading.Thread(target=s.serve_forever,daemon=True).start()
def probe(f):
    d=json.loads(subprocess.run(['ffprobe','-v','error','-show_streams','-show_format','-of','json',f],capture_output=True,text=True).stdout or '{}')
    return ' '.join(f"{s.get('codec_name')}{':%sx%s'%(s['width'],s['height']) if 'width' in s else ''}{'(cover)' if s.get('disposition',{}).get('attached_pic') else ''}" for s in d.get('streams',[]))+f" {float(d.get('format',{}).get('duration',0) or 0):.1f}s"
def plays(f):
    return subprocess.run(['ffmpeg','-v','error','-xerror','-i',f,'-f','null','-'],capture_output=True,text=True).stderr.strip()[:200] or 'plays'
# What FFmpeg is asked to do for Cookies, one by one. {m} is where the files are, {o} where the result goes.
TRY=(
 ('join','-i {m}/v.mp4 -i {m}/a.m4a -c copy -map 0:v:0 -map 1:a:0 {o}.mp4'),
 ('join-vp9-opus','-i {m}/v9.webm -i {m}/a.webm -c copy -map 0:v:0 -map 1:a:0 {o}.mp4'),
 ('join-webm','-i {m}/v9.webm -i {m}/a.webm -c copy {o}.webm'),('join-mkv','-i {m}/v8.webm -i {m}/a.ogg -c copy {o}.mkv'),
 ('mp3','-i {m}/a.m4a -vn -acodec libmp3lame -q:a 0 {o}.mp3'),('mp3-320','-i {m}/a.webm -vn -acodec libmp3lame -b:a 320k {o}.mp3'),
 ('m4a','-i {m}/a.webm -vn -acodec aac -q:a 2 -f ipod {o}.m4a'),('m4a-copy','-i {m}/whole.mp4 -vn -acodec copy -bsf:a aac_adtstoasc {o}.m4a'),
 ('opus','-i {m}/a.m4a -vn -acodec libopus {o}.opus'),('opus-copy','-i {m}/a.webm -vn -acodec copy {o}.opus'),('wav','-i {m}/a.mp3 -vn -f wav {o}.wav'),('flac','-i {m}/a.mp3 -vn -acodec flac {o}.flac'),
 ('wav-from-ogg','-i {m}/a.ogg {o}.wav'),('wav-from-ac3','-i {m}/a.ac3 {o}.wav'),('wav-from-flac','-i {m}/a.flac {o}.wav'),
 ('cut','-ss 3 -t 5 -i {m}/whole.mp4 -c:v libx264 -c:a aac {o}.mp4'),('cut-vp9','-ss 3 -t 3 -i {m}/v9.webm -c:v libvpx-vp9 -deadline realtime -cpu-used 8 {o}.webm'),
 ('gif','-i {m}/whole.mp4 -filter_threads 1 -an -t 4 -vf fps=12,scale=480:480:force_original_aspect_ratio=decrease:flags=lanczos,split[a][b];[a]palettegen=stats_mode=single[p];[b][p]paletteuse=new=1:dither=bayer -loop 0 {o}.gif'),
 ('cover-webp','-i {m}/cover.webp -update 1 -bsf:v mjpeg2jpeg {o}.jpg'),('cover-webp-plain','-i {m}/cover.webp {o}.jpg'),('cover-png','-i {m}/cover.png {o}.jpg'),
 ('cover-in-mp4','-i {m}/whole.mp4 -i {m}/cover.png -map 0 -map 1 -c copy -disposition:v:1 attached_pic {o}.mp4'),('cover-in-mp3','-i {m}/a.mp3 -i {m}/cover.png -map 0:a -map 1 -c copy -id3v2_version 3 {o}.mp3'),
 ('subtitles','-i {m}/en.vtt -f srt {o}.srt'),('subtitles-in','-i {m}/whole.mp4 -i {m}/en.vtt -map 0 -map 1 -c copy -c:s mov_text -metadata:s:s:0 language=eng {o}.mp4'),
 ('hls','-i http://10.0.2.2:8000/m/hls/master.m3u8 -c copy {o}.mp4'),('dash','-i http://10.0.2.2:8000/m/dash/m.mpd -c copy {o}.mp4'),('dash-webm','-i http://10.0.2.2:8000/m/dash9/m.mpd -c copy {o}.mkv'),
 ('to-wmv','-i {m}/old.wmv -t 2 {o}.wmv'),('to-mpg','-i {m}/old.ts -t 2 -f mpeg {o}.mpg'),('cut-webm','-ss 2 -t 2 -i {m}/v9.webm -i {m}/a.webm {o}.webm'),('cut-avi','-ss 1 -t 1 -i {m}/old.avi {o}.avi'),('ts-to-mp4','-i {m}/old.ts -c copy -f mp4 {o}.mp4'),
 *((n,'-i {m}/%s -t 2 -c:v libx264 -preset ultrafast -c:a aac {o}.mp4'%f) for n,f in (('from-hevc','hevc.mp4'),('from-av1','av1.mp4'),('from-vp8','v8.webm'),('from-avi','old.avi'),('from-flv','old.flv'),('from-3gp','old.3gp'),('from-wmv','old.wmv'),('from-ts','old.ts'))),
)
SECURE=(('site-with-good-papers','https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8',True),
 ('site-with-own-papers','https://10.0.2.2:8443/m/whole.mp4',False),('site-with-anothers-papers','https://wrong.host.badssl.com/',False),('site-with-old-papers','https://expired.badssl.com/',False))
