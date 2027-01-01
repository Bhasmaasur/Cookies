import sys,os,subprocess; sys.path.insert(0,os.path.dirname(__file__))
import media; from tools_matrix import matrix
log=open('out/log.txt','w')
def say(*a): s=' '.join(map(str,a)); print(s,flush=True); log.write(s+'\n'); log.flush()
def adb(*a,t=300): return subprocess.run(['adb',*a],capture_output=True,timeout=t).stdout.decode('utf8','replace')
subprocess.run('git fetch -q --depth 1 origin phone-check-results && git archive FETCH_HEAD ffmpeg-arm64-v8a/libs ffmpeg-armeabi-v7a/libs | tar x',shell=True,check=True)
media.make(); media.secure(); adb('push','site/m','/data/local/tmp/'); adb('push','/etc/ssl/certs/ca-certificates.crt','/data/local/tmp/roots.pem')
for a in ('arm64-v8a','armeabi-v7a'):
    d=f'/data/local/tmp/{a}'; adb('push',f'ffmpeg-{a}/libs',d); adb('shell',f'chmod 755 {d}/*')
    say(a,adb('shell',f'LD_LIBRARY_PATH={d} {d}/libffmpeg.so -hide_banner -version 2>&1 | head -5; file {d}/libffmpeg.so'))
    say(a,'not as it should be:',matrix(say,f'LD_LIBRARY_PATH={d} SSL_CERT_FILE=/data/local/tmp/roots.pem',f'{d}/libffmpeg.so',a,adb))
