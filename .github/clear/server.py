# A small site with a sign-in that keeps something in every place a site can. The engine is told to treat it as secure.
import http.server as h,time,threading
log=open('out/requests.log','a'); gate=threading.Lock(); served=0
V='<meta name=viewport content="width=device-width,initial-scale=1">'
KEEP='''<script>
localStorage.setItem('kept','yes'); sessionStorage.setItem('kept','yes');
const o=indexedDB.open('shop',1); o.onupgradeneeded=()=>o.result.createObjectStore('basket'); o.onsuccess=()=>{const t=o.result.transaction('basket','readwrite'); t.objectStore('basket').put('yes','kept'); t.oncomplete=()=>o.result.close()};
caches.open('shop-v1').then(c=>c.put('/offline',new Response('kept')));
navigator.serviceWorker.register('/sw.js').then(()=>document.title+=' ready',e=>document.title+=' '+e);
</script>'''
class H(h.BaseHTTPRequestHandler):
    def out(self,b,kind='text/html',*heads,code=200):
        b=b.encode() if isinstance(b,str) else b; self.send_response(code); self.send_header('Content-Type',kind); self.send_header('Content-Length',str(len(b)))
        if not any(k=='Cache-Control' for k,_ in heads): self.send_header('Cache-Control','no-store')
        for k,v in heads: self.send_header(k,v)
        self.end_headers(); self.wfile.write(b)
    def do_POST(self): self.rfile.read(int(self.headers.get('Content-Length') or 0)); self.go(True)
    def do_GET(self): self.go(False)
    def go(self,posted):
        global served
        p=self.path.split('?')[0]; c=self.headers.get('Cookie') or ''
        with gate: log.write(f'{time.strftime("%H:%M:%S")} {self.command} {self.path} | {c}\n'); log.flush()
        if p=='/kept.js':
            served+=1; return self.out(f'window.copy={served}','text/javascript',('Cache-Control','public, max-age=864000, immutable'))
        if p=='/sw.js': return self.out('self.addEventListener("install",()=>self.skipWaiting())','text/javascript')
        if p=='/file': return self.out(b'x'*3000,'application/zip',('Content-Disposition','attachment; filename="holiday.zip"'))
        if p=='/login': return self.out(f'<title>Sign in</title>{V}<form method=post action=/in style="padding:16px"><input id=u name=user autocomplete=username style="display:block;height:60px;width:90%;font-size:24px"><input id=p name=pass type=password autocomplete=current-password style="display:block;height:60px;width:90%;margin:20px 0;font-size:24px"><button id=b style="height:70px;width:90%;font-size:24px">Go</button></form>')
        if p=='/in': return self.out(f'<title>Welcome</title>{V}<h1>Welcome</h1><script src=/kept.js></script>{KEEP}','text/html',('Set-Cookie','session=sam4711; Path=/; HttpOnly; Max-Age=864000'),('Set-Cookie','seen=yes; Path=/; Max-Age=864000'))
        if p in('/account','/other'):
            who='Signed in as Sam' if 'sam4711' in c else 'Signed out'
            return self.out(f'<title>{p[1:].title()}: {who}</title>{V}<h1>{who}</h1><script src=/kept.js></script>'+'<p>Words. </p>'*60)
        return self.out('',code=404)
    def log_message(self,*a): pass
h.ThreadingHTTPServer(('',8000),H).serve_forever()
