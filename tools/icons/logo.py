import skia, math, sys
S=1024
def col(h,a=1.0): h=h.lstrip('#'); return skia.Color4f(int(h[0:2],16)/255,int(h[2:4],16)/255,int(h[4:6],16)/255,a)
def lin(p0,p1,stops): return skia.GradientShader.MakeLinear([skia.Point(*p0),skia.Point(*p1)],[col(*s[1:]) .toColor() for s in stops],[s[0] for s in stops])
def rad(c,r,stops): return skia.GradientShader.MakeRadial(skia.Point(*c),r,[col(*s[1:]).toColor() for s in stops],[s[0] for s in stops])
def sweep(c,stops): return skia.GradientShader.MakeSweep(c[0],c[1],[col(*s[1:]).toColor() for s in stops],[s[0] for s in stops])
def P(**k): return skia.Paint(AntiAlias=True,**k)
def circle(x,y,r): p=skia.Path(); p.addCircle(x,y,r); return p
def squircle(x,y,w,n=5.0):
    p=skia.Path(); c=w/2
    for i in range(720):
        t=2*math.pi*i/720; ct,st=math.cos(t),math.sin(t)
        px=x+c+c*math.copysign(abs(ct)**(2/n),ct); py=y+c+c*math.copysign(abs(st)**(2/n),st)
        p.moveTo(px,py) if i==0 else p.lineTo(px,py)
    p.close(); return p
def cookie(cx,cy,R):
    """A round cookie with a soft, slightly uneven edge and one clear bite at the top right."""
    p=skia.Path(); n=360
    for i in range(n):
        t=2*math.pi*i/n; r=R*(1+0.0035*math.sin(6*t+0.6))
        q=(cx+r*math.cos(t),cy+r*math.sin(t)); p.moveTo(*q) if i==0 else p.lineTo(*q)
    p.close()
    a=math.radians(-43)
    bite=skia.Path()
    for da,d,rr in ((0,1.05,0.36),(-0.37,1.07,0.235),(0.375,1.07,0.245)):
        bite=skia.Op(bite,circle(cx+R*d*math.cos(a+da),cy+R*d*math.sin(a+da),R*rr),skia.kUnion_PathOp) if not bite.isEmpty() else circle(cx+R*d*math.cos(a+da),cy+R*d*math.sin(a+da),R*rr)
    q=skia.Op(p,bite,skia.kDifference_PathOp)
    # Glass has no sharp corners: shrink and grow it again, which rounds every one that sticks out.
    def band(path,w):
        o=skia.Path(); skia.Paint(AntiAlias=True,Style=skia.Paint.kStroke_Style,StrokeWidth=2*w,StrokeJoin=skia.Paint.kRound_Join).getFillPath(path,o); return skia.Simplify(o)
    w=R*0.052; q=skia.Simplify(q); q=skia.Op(q,band(q,w),skia.kDifference_PathOp); return skia.Op(q,band(q,w),skia.kUnion_PathOp)
CHIPS=[(-0.33,-0.50,0.158,-18),(-0.60,0.06,0.118,8),(0.02,-0.04,0.178,22),(0.53,0.20,0.132,-14),(-0.24,0.50,0.165,14),(0.27,0.60,0.120,-8)]
def inner(c,path,blur,dx,dy,color,mode=skia.BlendMode.kSrcOver):
    """Light or shade along the inside of an edge."""
    c.save(); c.clipPath(path,True); b=path.getBounds(); o=skia.Path(); o.addRect(b.makeOutset(400,400)); hole=skia.Path(path); hole.offset(dx,dy)
    ring=skia.Op(o,hole,skia.kDifference_PathOp); c.drawPath(ring,P(Color4f=color,MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,blur),BlendMode=mode)); c.restore()
# What an icon has under its cookie, and on it (see icons.py).
UNDER=None; DECO=None
THEMES={
 'light': dict(bg=[(0,'FFFDF8'),(0.55,'FFF0D9'),(1,'FFDDB0')],body=[(0,'FFD27A'),(0.45,'F5A344'),(1,'D86F22')],alpha=1,edge='B4500F',chip=[(0,'8A4B26'),(0.5,'5A2B14'),(1,'351508')],shadow=('B4611C',0.42),glow='FFE9B8'),
 'dark':  dict(bg=[(0,'3A3A3E'),(0.5,'1C1C1F'),(1,'0A0A0B')],body=[(0,'FFCE70'),(0.45,'F0963A'),(1,'BE5716')],alpha=0.97,edge='8E3A08',chip=[(0,'7A3F1F'),(0.5,'47200E'),(1,'230D05')],shadow=('000000',0.65),glow='FFDFA0'),
 'clear': dict(bg=[(0,'BFD9F2'),(0.5,'8FB2DA'),(1,'6A83C4')],body=[(0,'FFFFFF',0.72),(0.5,'FFFFFF',0.42),(1,'FFFFFF',0.30)],alpha=1,edge='FFFFFF',chip=[(0,'2C4A8C',0.55),(1,'1D3470',0.38)],shadow=('1B2E5C',0.35),glow='FFFFFF'),
}
def bg(c,t,path=None):
    pa=P(Shader=lin((S*0.2,0),(S*0.8,S),t['bg'])); c.drawPath(path,pa) if path else c.drawRect(skia.Rect(0,0,S,S),pa)
    c.save(); 
    if path: c.clipPath(path,True)
    c.drawRect(skia.Rect(0,0,S,S),P(Shader=rad((S*0.28,S*0.10),S*0.85,[(0,'FFFFFF',0.42 if t is not THEMES['dark'] else 0.13),(1,'FFFFFF',0)])))
    c.restore()
def draw(c,t,cx,cy,R,clear=False):
    ck=cookie(cx,cy,R); sc=R/330.0
    if UNDER: UNDER(c,t,cx,cy,R,sc)
    # Its shadow: a wide soft one and a tight one, in the colour of the light that comes through.
    for dy,bl,k in ((54*sc,42*sc,0.75),(16*sc,12*sc,0.55)):
        s=skia.Path(ck); s.offset(0,dy); c.save()
        if clear: c.clipPath(ck,skia.ClipOp.kDifference,True)
        c.drawPath(s,P(Color4f=col(t['shadow'][0],t['shadow'][1]*k),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,bl))); c.restore()
    c.drawPath(ck,P(Shader=lin((cx-R*0.55,cy-R*0.85),(cx+R*0.55,cy+R*0.95),t['body']),Alphaf=t['alpha']))
    c.save(); c.clipPath(ck,True)
    c.drawCircle(cx-R*0.30,cy-R*0.42,R*1.05,P(Shader=rad((cx-R*0.30,cy-R*0.42),R*1.05,[(0,t['glow'],0.75 if not clear else 0.35),(0.55,t['glow'],0.16),(1,t['glow'],0)])))
    # Light gathers again where it leaves the glass.
    c.drawCircle(cx+R*0.42,cy+R*0.78,R*0.62,P(Shader=rad((cx+R*0.42,cy+R*0.78),R*0.62,[(0,t.get('out','FFD08A') if not clear else 'FFFFFF',0.62),(1,t.get('out','FFD08A') if not clear else 'FFFFFF',0)]),BlendMode=skia.BlendMode.kScreen))
    c.restore()
    if not clear:
        inner(c,ck,34*sc,0,-22*sc,col(t['edge'],0.55)); inner(c,ck,9*sc,0,-6*sc,col(t['edge'],0.35))
    inner(c,ck,20*sc,8*sc,16*sc,col('FFFFFF',0.62 if not clear else 0.7)); inner(c,ck,4*sc,2*sc,4*sc,col('FFFFFF',0.75))
    for x,y,r,rot in CHIPS:
        chip(c,t,cx+x*R,cy+y*R,r*R,rot,sc,clear)
    if DECO:
        c.save(); c.clipPath(ck,True); DECO(c,t,cx,cy,R,sc); c.restore()
    # The bright rim that says glass: strongest where the light comes from and where it goes out.
    rim=P(Style=skia.Paint.kStroke_Style,StrokeWidth=5.2*sc,Shader=sweep((cx,cy),[(0,'FFFFFF',0.20),(0.10,'FFFFFF',0.75),(0.22,'FFFFFF',0.28),(0.40,'FFFFFF',0.22),(0.60,'FFFFFF',1.0),(0.74,'FFFFFF',0.95),(0.88,'FFFFFF',0.35),(1,'FFFFFF',0.20)]))
    c.save(); c.clipPath(ck,True); rim.setStrokeWidth(10.4*sc); c.drawPath(ck,rim); c.restore()
    # A long soft reflection across the top.
    g=skia.Path(); g.addOval(skia.Rect(cx-R*0.98,cy-R*1.28,cx+R*0.62,cy-R*0.10)); g=skia.Op(g,ck,skia.kIntersect_PathOp)
    c.drawPath(g,P(Shader=lin((cx-R*0.3,cy-R),(cx-R*0.1,cy-R*0.10),[(0,'FFFFFF',0.42),(0.7,'FFFFFF',0.10),(1,'FFFFFF',0.0)]),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,3*sc)))
def chip(c,t,x,y,r,rot,sc,clear):
    c.save(); c.translate(x,y); c.rotate(rot); c.scale(1.06,0.94)
    p=squircle(-r,-r,2*r,2.35)
    if clear:
        c.drawPath(p,P(Shader=lin((0,-r),(0,r),t['chip']))); inner(c,p,r*0.22,0,r*0.16,col('14265A',0.45)); inner(c,p,r*0.06,0,-r*0.07,col('FFFFFF',0.85)); c.restore(); return
    s=skia.Path(p); s.offset(0,r*0.16); c.drawPath(s,P(Color4f=col(t['edge'],0.55),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,r*0.14)))
    c.drawPath(p,P(Shader=lin((-r*0.4,-r),(r*0.4,r),t['chip'])))
    inner(c,p,r*0.20,0,-r*0.16,col('000000',0.45)); inner(c,p,r*0.10,r*0.03,r*0.10,col('FFD9B0',0.75))
    c.save(); c.clipPath(p,True)
    c.drawOval(skia.Rect(-r*0.62,-r*0.80,r*0.28,-r*0.18),P(Shader=lin((0,-r*0.8),(0,-r*0.15),[(0,'FFFFFF',0.72),(1,'FFFFFF',0.04)]),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,r*0.05)))
    c.drawOval(skia.Rect(-r*0.35,r*0.42,r*0.70,r*0.98),P(Color4f=col('FFB673',0.30),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,r*0.16)))
    c.restore(); c.restore()
def surface(w,h): return skia.Surface(w,h)
def save(s,f): s.makeImageSnapshot().save(f,skia.kPNG)
if __name__=='__main__':
    sh=surface(3*1100+100,1500); c=sh.getCanvas(); c.clear(skia.ColorSetARGB(255,238,238,243))
    for i,n in enumerate(('light','dark','clear')):
        t=THEMES[n]; c.save(); c.translate(100+i*1100,90); q=squircle(0,0,S)
        qs=skia.Path(q); qs.offset(0,14); c.drawPath(qs,P(Color4f=col('000000',0.18),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,24)))
        bg(c,t,q); draw(c,t,S/2,S/2+6,376,n=='clear')
        c.save(); c.clipPath(q,True); c.drawPath(q,P(Style=skia.Paint.kStroke_Style,StrokeWidth=9,Shader=lin((0,0),(S*0.7,S),[(0,'FFFFFF',0.9),(0.45,'FFFFFF',0.12),(1,'FFFFFF',0.4)]))); c.restore(); c.restore()
        for j,z in enumerate((192,120,72)):
            c.save(); c.translate(180+i*1100+[0,250,430][j],1180+[0,40,64][j]); k=z/S; c.scale(k,k); bg(c,t,q); draw(c,t,S/2,S/2+6,376,n=='clear'); c.restore()
    save(sh,'sheet.png')
