import http.server as h,os,time,threading
from urllib.parse import urlparse,parse_qs
os.makedirs('out',exist_ok=True); log=open('out/requests.log','a'); gate=threading.Lock()
LD='<script type="application/ld+json">{"@context":"https://schema.org","@type":"VideoObject","name":"%s","description":"Made for a test","uploadDate":"2026-01-01","contentUrl":"http://10.0.2.2:8000/slow/m/hls/master.m3u8"}</script>'
BIG='<meta name=viewport content="width=device-width,initial-scale=1"><body style="margin:0"><a href="%s" style="display:block;height:70vh;margin-top:12vh;background:#bde;font-size:30px;text-align:center">%s</a>'
class H(h.SimpleHTTPRequestHandler):
    def html(self,b,*heads):
        b=b.encode(); self.send_response(200); self.send_header('Content-Type','text/html'); self.send_header('Content-Length',str(len(b)))
        for k,v in heads: self.send_header(k,v)
        self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        p=self.path.split('?')[0]; q=parse_qs(urlparse(self.path).query)
        with gate: log.write(f'{time.strftime("%H:%M:%S")} {self.path} | {self.headers.get("Cookie")} | {(self.headers.get("User-Agent") or "")[:20]}\n'); log.flush()
        if p=='/nothing': self.send_response(204); self.end_headers(); return
        # A site with a sign-in, a slow file and a slow video.
        if p in('/one','/two'):
            n,who=(('First','you4711') if p=='/one' else ('Second','guest42'))
            return self.html(f'<title>{n} visitor</title>'+BIG%('/paper','The paper')+f'<p>{n} visitor</p>',('Set-Cookie',f'who={who}; Path=/; HttpOnly; Max-Age=86400'))
        if p=='/clip.html': return self.html('<title>My clip</title>'+LD%'My clip'+'<h1>My clip</h1>')
        if p=='/paper':
            b=((self.headers.get('Cookie') or 'nobody')+'\n').encode(); b=b*(1_200_000//len(b))
            self.send_response(200); self.send_header('Content-Type','application/zip'); self.send_header('Content-Disposition','attachment; filename="diary.zip"'); self.send_header('Content-Length',str(len(b))); self.end_headers()
            try:
                for i in range(0,len(b),20_000): self.wfile.write(b[i:i+20_000]); time.sleep(1)
            except OSError: pass
            return
        if p.startswith('/slow/'):
            self.path=self.path[5:]
            if p.endswith(('.m4s','.ts')): time.sleep(9)
            return super().do_GET()
        if p=='/slow': time.sleep(25)
        if p in('/slow','/file'):
            b=b'<h1>Here</h1>' if p=='/slow' else b'x'*2000
            self.send_response(200); self.send_header('Content-Type','text/html' if p=='/slow' else 'application/zip')
            if p=='/file': self.send_header('Content-Disposition','attachment; filename="file.zip"')
            self.send_header('Content-Length',str(len(b))); self.end_headers(); self.wfile.write(b); return
        if p=='/gone': self.send_response(404); self.send_header('Content-Length','0'); self.end_headers(); return
        super().do_GET()
    def log_message(self,*a): pass
os.makedirs('out',exist_ok=True); os.chdir('site'); h.ThreadingHTTPServer(('',8000),H).serve_forever()
