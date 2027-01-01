import http.server as h,os,time
class H(h.SimpleHTTPRequestHandler):
    def do_GET(self):
        p=self.path.split('?')[0]
        if p=='/nothing': self.send_response(204); self.end_headers(); return
        if p=='/slow': time.sleep(25)
        if p in('/slow','/file'):
            b=b'<h1>Here</h1>' if p=='/slow' else b'x'*2000
            self.send_response(200); self.send_header('Content-Type','text/html' if p=='/slow' else 'application/zip')
            if p=='/file': self.send_header('Content-Disposition','attachment; filename="file.zip"')
            self.send_header('Content-Length',str(len(b))); self.end_headers(); self.wfile.write(b); return
        if p=='/gone': self.send_response(404); self.send_header('Content-Length','0'); self.end_headers(); return
        super().do_GET()
os.chdir('site'); h.ThreadingHTTPServer(('',8000),H).serve_forever()
