import sys,os,subprocess,glob,zipfile; sys.path.insert(0,os.path.dirname(__file__))
import media; from tools_matrix import matrix
log=open('out/log.txt','w')
def say(*a): s=' '.join(map(str,a)); print(s,flush=True); log.write(s+'\n'); log.flush()
def adb(*a,t=300): return subprocess.run(['adb',*a],capture_output=True,timeout=t).stdout.decode('utf8','replace')
def run(c): subprocess.run(c,shell=True,check=True)
run('git fetch -q --depth 1 origin phone-check-results && git archive FETCH_HEAD ffmpeg-arm64-v8a/libs ffmpeg-armeabi-v7a/libs | tar x')
# The one Cookies had before, for comparison: what fails with both is this phone's doing.
run('curl -fsSL -o old.aar https://repo1.maven.org/maven2/io/github/junkfood02/youtubedl-android/ffmpeg/0.18.1/ffmpeg-0.18.1.aar && unzip -q -o old.aar "jni/*" -d old')
for a in ('arm64-v8a','armeabi-v7a'):
    os.makedirs(f'ffmpeg-old-{a}/libs',exist_ok=True)
    with zipfile.ZipFile(f'old/jni/{a}/libffmpeg.zip.so') as z:
        for n in z.namelist():
            if n.startswith('usr/lib/') and '.so' in n and not n.endswith('/'): open(f'ffmpeg-old-{a}/libs/'+os.path.basename(n),'wb').write(z.read(n))
    for n in ('libffmpeg.so','libffprobe.so'): run(f'cp old/jni/{a}/{n} ffmpeg-old-{a}/libs/')
media.make(); media.secure(); adb('push','site/m','/data/local/tmp/'); adb('push','/etc/ssl/certs/ca-certificates.crt','/data/local/tmp/roots.pem')
kinds=adb('shell','getprop ro.product.cpu.abilist'); R={}
for v in sys.argv[1:] or ('arm64-v8a','armeabi-v7a','old-arm64-v8a','old-armeabi-v7a'):
    a=v.replace('old-','')
    if a not in kinds: say(v,'this phone can\'t'); continue
    d=f'/data/local/tmp/{v}'; adb('push',f'ffmpeg-{v}/libs',d); adb('shell',f'chmod 755 {d}/*')
    # What runs ARM programs here looks for their parts in one place only.
    l='/system/lib64/arm64' if '64' in a else '/system/lib/arm'; t=f'/data/local/tmp/all-{v}'
    adb('shell',f'umount {l}; cp -a {l} {t}; for f in {d}/*.so*; do case $f in */libffmpeg.so|*/libffprobe.so|*/libz.so*|*/libc.so|*/libm.so) ;; *) cp $f {t}/;; esac; done; mount -o bind {t} {l}')
    E=f'LD_LIBRARY_PATH={d} SSL_CERT_FILE=/data/local/tmp/roots.pem'; adb('logcat','-c')
    R[v]=matrix(say,E,f'{d}/libffmpeg.so',v,adb); say(v,'not as it should be:',R[v])
    crash='\n'.join(x for x in adb('logcat','-d','-b','crash,main').splitlines() if any(w in x for w in ('DEBUG','Abort','abort','Fatal','FORTIFY','stack corruption')))
    say('why it stopped:',crash[:3500] or 'nothing stopped')
    if 'cut' in R[v]:
        for x in ('-x264-params asm=0','-threads 1','-preset ultrafast','-x264-params asm=0:threads=1'):
            say(x,adb('shell',f'cd /data/local/tmp; {E} {d}/libffmpeg.so -hide_banner -nostdin -y -loglevel warning -i m/whole.mp4 -t 2 -c:v libx264 {x} -an x.mp4 2>&1; echo EXIT $?')[-500:])
