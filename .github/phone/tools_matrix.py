# Each thing FFmpeg does for Cookies, on the phone; the results are looked at on the computer.
import subprocess,os,shlex
from media import TRY,SECURE,probe,plays
def matrix(say,env,ffmpeg,name,adb):
    """[ffmpeg]: the program on the phone. Returns what went wrong."""
    D='/data/local/tmp/made'; os.makedirs('made/'+name,exist_ok=True); bad=[]
    def run(a,t=240):
        c=f'mkdir -p {D}; cd {D}; {env} {ffmpeg} -hide_banner -nostdin -y -loglevel warning {a} 2>&1; echo EXIT $?'
        try: return subprocess.run(['adb','shell',c],capture_output=True,timeout=t).stdout.decode('utf8','replace').strip()
        except subprocess.TimeoutExpired: return 'TOO LONG'
    say('==',name,subprocess.run(['adb','shell',f'{env} {ffmpeg} -hide_banner -version'],capture_output=True,text=True).stdout.splitlines()[:1])
    for n,a in TRY:
        a=' '.join(shlex.quote(x) for x in a.format(m='/data/local/tmp/m',o=f'{D}/{n}').split(' ')); out=run(a); ext=a.split(' ')[-1].rsplit('.',1)[-1].strip("'")
        f=f'made/{name}/{n}.{ext}'; subprocess.run(['adb','pull',f'{D}/{n}.{ext}',f],capture_output=True)
        ok=out.endswith('EXIT 0') and os.path.exists(f); p=(probe(f),'plays' if f.endswith('.srt') and 'Second' in open(f).read() else plays(f)) if ok else ''
        good=ok and p[1]=='plays'; say('ok ' if good else 'NO ',n,p if ok else '',''if good else out[-700:])
        if not good: bad.append(n)
    for n,u,wanted in SECURE:
        out=run(f'-t 2 -i {u} -map 0:v:0 -c copy {n}.mp4',100); opened=out.endswith('EXIT 0'); said=[l for l in out.splitlines() if 'ertificate' in l or 'verif' in l.lower() or 'rror' in l][:3]
        # What the last two serve isn't a video, so there what counts is that it's turned away for its certificate.
        good=opened if wanted else (not opened and any('ertificate' in l or 'verif' in l.lower() for l in said)); say('ok ' if good else 'NO ',n,'opened' if opened else 'refused',said)
        if not good: bad.append(n)
    rare=sorted(os.listdir('site/m/rare'))
    for n in rare:
        out=run(f'-i /data/local/tmp/m/rare/{n} -t 1 -f null -',60); opened=out.endswith('EXIT 0')
        say('ok ' if not opened else 'NO ','rare',n,'opened' if opened else 'refused: '+' / '.join(out.splitlines()[-3:-1])[:160])
        if opened: bad.append('rare '+n)
    return bad
