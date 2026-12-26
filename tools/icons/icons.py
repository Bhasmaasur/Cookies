"""Draws the app icons. Needs skia-python and Pillow.

    python3 tools/icons/icons.py app/src/main/res [pictures]   the icons, and the large ones for the store in [pictures]
    python3 tools/icons/icons.py                               one sheet with all of them, set.png
"""
import math, sys, os, io
from logo import *
import skia
W='FFFFFF'
OUT=sys.argv[2] if len(sys.argv)>2 else '.'
def L(*h): n=len(h); return [(i/(n-1),x) if isinstance(x,str) else (i/(n-1),)+x for i,x in enumerate(h)]
CH=L('8A4B26','5A2B14','351508')          # chocolate
MILK=L('FFFFFF','FFF6E6','EBD3AE')          # white chocolate
def T(bg,body,chip=CH,edge='8E3A08',shadow=('5A2A10',0.42),glow='FFFFFF',shape='round',clear=False,out=None,extra=None,chips=None,light=0.42):
    return dict(bg=L(*bg),body=L(*body),chip=chip,edge=edge,shadow=shadow,glow=glow,shape=shape,clear=clear,alpha=1,out=out or glow,extra=extra,chips=chips,light=light)
GL=((W,0.80),(W,0.50),(W,0.36))
def hole(h): return L((h,0.62),(h,0.42))
ICONS=[
 # the house icons
 ('Golden','Cookies',T(('FFFDF8','FFF0D9','FFDDB0'),('FFD27A','F5A344','D86F22'),edge='B4500F',shadow=('B4611C',0.42),glow='FFE9B8',out='FFD08A')),
 ('Midnight','Cookies',T(('3A3A3E','1C1C1F','0A0A0B'),('FFCE70','F0963A','BE5716'),shadow=('000000',0.65),glow='FFDFA0',out='FFD08A',light=0.13)),
 ('Clear','Cookies',T(('BFD9F2','8FB2DA','6A83C4'),GL,hole('2C4A8C'),shadow=('1B2E5C',0.35),clear=True)),
 ('DoubleChoc','Cookies',T(('F6E7D8','E3C3A4','C99872'),('8E5836','65381F','40200F'),MILK,edge='2A1206',shadow=('4A2410',0.5),glow='D9A27C',out='B87B52')),
 # flavours
 ('Strawberry','Flavours',T(('FFF1F4','FFD3DD','FFA9BE'),('FFC2CF','FF8FA8','EE5B7E'),L('F2456B','C91F48','8F0F30'),edge='B02650',shadow=('B52A52',0.38),out='FFD0DA')),
 ('Pistachio','Flavours',T(('F8FCEC','E2F0C0','C2DB8C'),('E1F0A8','B5D36A','86AC3C'),L('6E8F2A','4C6A17','2F450B'),edge='557A1C',shadow=('4F6E1A',0.38),out='F0FFC0')),
 ('MintChip','Flavours',T(('EEFFFA','C5F5E6','8FE3CC'),('D2FFF1','8CEBD2','4CC7A9'),CH,edge='1E8A70',shadow=('146B57',0.36),out='E6FFF8')),
 ('Blueberry','Flavours',T(('EEF1FF','CDD5FF','9FAEFF'),('C3CCFF','8A9AF5','5566D6'),L('4152C2','2A3795','161E5E'),edge='3340A5',shadow=('2C3893',0.40),out='D5DCFF')),
 ('RedVelvet','Flavours',T(('FFF3EE','F8D2C8','E9A294'),('E8574A','B9271F','7C100D'),MILK,edge='560806',shadow=('6B120D',0.45),glow='FF9C8A',out='FF8C78')),
 ('Lemon','Flavours',T(('FFFEF0','FFF6B8','FFE66B'),('FFF6A8','FFE04D','F2B90C'),MILK,edge='C48A00',shadow=('A87A00',0.36),out='FFFBD0')),
 ('Lavender','Flavours',T(('F8F1FF','E3D0FF','C3A2FA'),('E9D6FF','C19CF7','9264DC'),L('7A45C4','552A96','331461'),edge='6836B5',shadow=('55299A',0.38),out='F0E2FF')),
 ('Confetti','Flavours',T(('F2FBFF','D8EFFF','B4DCFF'),('FFF3DC','F8DDB0','E6B878'),edge='B5803C',shadow=('5E7FA0',0.38),out='FFF2D2',chips='sprinkles')),
 # moods
 ('Sunset','Moods',T(('FFB25C','FF5F6D','8E2DE2'),GL,hole('8A1D6A'),shadow=('6A1660',0.40),clear=True,light=0.25)),
 ('Ocean','Moods',T(('7FE7F0','2BB3D8','0B5FB4'),GL,hole('064A86'),shadow=('043C70',0.40),clear=True,light=0.25)),
 ('Forest','Moods',T(('A9E36F','36B27A','0B6B5E'),GL,hole('07503F'),shadow=('054236',0.40),clear=True,light=0.22)),
 ('Berry','Moods',T(('FF9CC8','E0458F','7A1C78'),GL,hole('6B1258'),shadow=('5A0F52',0.40),clear=True,light=0.22)),
 ('Aurora','Moods',T(('1B2440','0C1226','05070F'),('9CFFD8','4DB6FF','A35BFF'),L('12204A','0A1230','050817'),edge='3A3FA8',shadow=('000000',0.6),glow='E0FFF4',out='D9A8FF',light=0.12)),
 ('Flame','Moods',T(('3A1210','1E0807','0B0302'),('FFC24A','FF6A2A','D41E3C'),L('5A0E12','360608','1C0203'),edge='8C0E1E',shadow=('000000',0.6),glow='FFE6A8',out='FF9A6B',light=0.12)),
 # metals and paper
 ('Gold','Metals',T(('3B3423','1F1B12','0C0A06'),('FFF1B8','E3B84A','96691A'),L('6B4A12','44300B','261A05'),edge='6E4A0C',shadow=('000000',0.6),glow='FFFBE6',out='FFE9A6',light=0.14)),
 ('RoseGold','Metals',T(('FFF5F1','F9DDD4','EBB8AA'),('FFE0D6','E8A996','B66E5C'),L('8C4A3C','65312A','421C18'),edge='8E4B3C',shadow=('7D4236',0.38),out='FFE6DE')),
 ('Silver','Metals',T(('FBFCFE','E3E7EE','BFC6D2'),('FFFFFF','CCD2DC','8D96A6'),L('5D6675','3F4653','262B34'),edge='5E6878',shadow=('3C4657',0.38),out='FFFFFF')),
 ('Paper','Metals',T(('FFFFFF','F7F7F9','EAEAEE'),('FFFFFF','FBFBFC','ECECF0'),L('D9D9DF','C6C6CE','B0B0BA'),edge='B5B5C0',shadow=('5A5A68',0.30),out='FFFFFF')),
 ('Ink','Metals',T(('2A2A2D','141416','050506'),('5A5A60','2C2C30','121214'),L('F4F4F6','D6D6DC','A8A8B2'),edge='000000',shadow=('000000',0.7),glow='B8B8C4',out='8A8A96',light=0.12)),
 # shapes
 ('Heart','Shapes',T(('FFF0F3','FFC7D3','FF8FA9'),('FFD6A0','F5A85A','DB7430'),edge='B4500F',shadow=('A8304F',0.40),glow='FFE9C8',out='FFD8A0',shape='heart',chips=[(-0.46,-0.30,0.15,-18),(0.30,-0.36,0.13,20),(-0.02,0.00,0.16,10),(0.44,0.10,0.11,-10),(-0.30,0.28,0.12,8),(0.08,0.48,0.12,-12)])),
 ('Star','Shapes',T(('EAF0FF','BCCBFF','7F92F0'),('FFE9A8','FFC94D','EE9A1B'),edge='B8690A',shadow=('2E3C93',0.42),glow='FFF8DC',out='FFF0B8',shape='star',chips=[(-0.02,-0.42,0.115,-10),(-0.32,-0.04,0.125,14),(0.30,-0.06,0.115,-16),(0.00,0.12,0.15,20),(-0.28,0.40,0.105,0),(0.31,0.40,0.11,8)])),
 ('Flower','Shapes',T(('FFF8E8','FFE0B8','FFBE7D'),('FFE3B0','F4B765','D98830'),edge='A95E14',shadow=('A05A18',0.40),glow='FFF2D6',out='FFE2B0',shape='flower',chips=[(0,0,0.20,12)]+[(0.52*math.cos(math.radians(a)),0.52*math.sin(math.radians(a)),0.095,a) for a in range(-90,270,60)])),
]
def smooth(path,w):
    def band(p,w):
        o=skia.Path(); skia.Paint(AntiAlias=True,Style=skia.Paint.kStroke_Style,StrokeWidth=2*w,StrokeJoin=skia.Paint.kRound_Join).getFillPath(p,o); return skia.Simplify(o)
    q=skia.Simplify(path); q=skia.Op(q,band(q,w),skia.kDifference_PathOp); q=skia.Op(q,band(q,w),skia.kUnion_PathOp)      # outer corners
    q=skia.Op(q,band(q,w*0.7),skia.kUnion_PathOp); return skia.Op(q,band(q,w*0.7),skia.kDifference_PathOp)                    # inner ones
def bitten(p,cx,cy,R,a,d,s=1.0):
    a=math.radians(a); b=circle(cx+R*d*math.cos(a),cy+R*d*math.sin(a),R*0.30*s)
    for da,dd,rr in ((-0.32,1.02,0.19),(0.32,1.02,0.20)): b=skia.Op(b,circle(cx+R*d*dd*math.cos(a+da*s),cy+R*d*dd*math.sin(a+da*s),R*rr*s),skia.kUnion_PathOp)
    return skia.Op(p,b,skia.kDifference_PathOp)
def body(shape,cx,cy,R):
    if shape=='round': return cookie(cx,cy,R)
    p=skia.Path()
    if shape=='heart':
        u=R*0.94; y=cy+R*0.02
        p.moveTo(cx,y-u*0.50); p.cubicTo(cx-u*0.20,y-u*0.98,cx-u*1.04,y-u*0.98,cx-u*1.04,y-u*0.28); p.cubicTo(cx-u*1.04,y+u*0.26,cx-u*0.42,y+u*0.62,cx,y+u*0.98)
        p.cubicTo(cx+u*0.42,y+u*0.62,cx+u*1.04,y+u*0.26,cx+u*1.04,y-u*0.28); p.cubicTo(cx+u*1.04,y-u*0.98,cx+u*0.20,y-u*0.98,cx,y-u*0.50); p.close()
        return smooth(bitten(p,cx,cy,R,-36,1.12,0.86),R*0.055)
    if shape=='star':
        for i in range(10):
            rr=R*(1.13 if i%2==0 else 0.66); a=math.radians(-90+36*i); q=(cx+rr*math.cos(a),cy+R*0.06+rr*math.sin(a)); p.moveTo(*q) if i==0 else p.lineTo(*q)
        p.close(); return smooth(bitten(smooth(p,R*0.17),cx,cy,R,-22,1.03,0.62),R*0.045)
    if shape=='flower':
        p=circle(cx,cy,R*0.62)
        for a in range(-90,270,60): p=skia.Op(p,circle(cx+R*0.63*math.cos(math.radians(a)),cy+R*0.63*math.sin(math.radians(a)),R*0.365),skia.kUnion_PathOp)
        return smooth(bitten(p,cx,cy,R,-45,1.13,0.78),R*0.05)
SPR=['FF4D6D','2EC4B6','FFC02E','5B7CFF','B05CFF','FF8A3D','37C871']
def sprinkle(c,x,y,r,rot,h,sc):
    c.save(); c.translate(x,y); c.rotate(rot); q=skia.Path(); q.addRRect(skia.RRect.MakeRectXY(skia.Rect(-r,-r*0.38,r,r*0.38),r*0.38,r*0.38))
    s=skia.Path(q); s.offset(0,r*0.18); c.drawPath(s,P(Color4f=col('8A5A20',0.5),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,r*0.14)))
    c.drawPath(q,P(Color4f=col(h))); inner(c,q,r*0.14,0,-r*0.12,col('000000',0.28)); inner(c,q,r*0.08,0,r*0.08,col('FFFFFF',0.85)); c.restore()
def icon(c,t,cx=S/2,cy=S/2+6,R=376):
    THEMES['_']=dict(t); import logo
    keep=(logo.cookie,logo.CHIPS); logo.cookie=lambda x,y,r: body(t['shape'],x,y,r)
    if t['chips']=='sprinkles': logo.CHIPS=[]
    elif t['chips']: logo.CHIPS=t['chips']
    # the light that leaves the glass takes the cookie's own colour
    draw(c,t,cx,cy,R,t['clear'])
    if t['chips']=='sprinkles':
        spots=[(-0.42,-0.58,30),(-0.05,-0.66,-35),(-0.70,-0.18,75),(-0.30,-0.20,-15),(0.10,-0.28,60),(-0.58,0.26,-40),(-0.12,0.14,20),(0.32,0.10,-70),(0.66,0.22,15),(-0.34,0.58,65),(0.06,0.50,-20),(0.44,0.52,40),(-0.02,0.82,5),(0.32,0.80,-50)]
        for i,(x,y,ro) in enumerate(spots): sprinkle(c,cx+x*R,cy+y*R,R*0.112,ro,SPR[i%7],R/330)
    logo.cookie,logo.CHIPS=keep
def back(c,t):
    c.drawRect(skia.Rect(0,0,S,S),P(Shader=lin((S*0.2,0),(S*0.8,S),t['bg'])))
    c.drawRect(skia.Rect(0,0,S,S),P(Shader=rad((S*0.28,S*0.10),S*0.85,[(0,W,t['light']),(1,W,0)])))
LABEL={'DoubleChoc':'Double Chocolate','MintChip':'Mint Chip','RedVelvet':'Red Velvet','RoseGold':'Rose Gold'}
def pil(sf):
    from PIL import Image
    im=sf.makeImageSnapshot(); return Image.frombytes('RGBA',(im.width(),im.height()),im.tobytes(colorType=skia.kRGBA_8888_ColorType) if False else im.toarray(colorType=skia.kRGBA_8888_ColorType).tobytes())
def mono(shape,chips):
    """The cookie as one flat shape with its chips cut out, in a 108 by 108 drawing."""
    k=108/1536; cx=cy=54; R=376*k; ps=[body(shape,S/2,S/2,376)]
    for x,y,r,_ in chips: ps.append(circle(S/2+x*376,S/2+y*376,r*376*0.95))
    out=[]
    for p in ps:
        m=skia.PathMeasure(p,True)
        while True:
            L_=m.getLength(); n=max(24,int(L_/14)); pts=[]
            for j in range(n):
                q=m.getPosTan(L_*j/n); q=q[0] if isinstance(q,tuple) else q; pts.append((54+(q.x()-S/2)*k,54+(q.y()-S/2)*k))
            out.append('M'+' L'.join('%.2f,%.2f'%q for q in pts)+' Z')
            if not m.nextContour(): break
    return ' '.join(out)
if __name__=='__main__' and len(sys.argv)>1:
    from PIL import Image
    D=sys.argv[1]; nd=D+'/drawable-nodpi'; an=D+'/drawable-anydpi-v26'; V='<?xml version="1.0" encoding="utf-8"?>\n'; total=0
    os.makedirs(nd,exist_ok=True)
    for name,shelf,t in ICONS:
        f='glaze_'+name.lower(); full=1536; off=(full-S)/2
        a=surface(full,full); c=a.getCanvas(); c.clear(0); c.translate(off,off); icon(c,t); fg=pil(a).resize((540,540),Image.LANCZOS)
        b=surface(full,full); c=b.getCanvas(); c.scale(1.5,1.5); back(c,t); bg=pil(b).convert('RGB').resize((216,216),Image.LANCZOS)
        d=surface(S,S); c=d.getCanvas(); back(c,t); icon(c,t); tile=pil(d).convert('RGB').resize((256,256),Image.LANCZOS)
        fg.save(f'{nd}/{f}_fg.webp',quality=88,alpha_quality=92,method=6); bg.save(f'{nd}/{f}_bg.webp',quality=92,method=6); tile.save(f'{nd}/{f}.webp',quality=90,method=6)
        total+=sum(os.path.getsize(f'{nd}/{f}{x}.webp') for x in('_fg','_bg',''))
        m='cookies_icon_mono' if t['shape']=='round' else 'glaze_'+t['shape']+'_mono'
        open(f'{an}/{f}_icon.xml','w').write(V+f'<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@drawable/{f}_bg" />\n    <foreground android:drawable="@drawable/{f}_fg" />\n    <monochrome android:drawable="@drawable/{m}" />\n</adaptive-icon>\n')
        if name=='Golden':
            for q,px in(('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)):
                e=surface(S,S); c=e.getCanvas(); c.clear(0); c.save(); c.clipPath(squircle(24,24,S-48),True); c.translate(24,24); c.scale((S-48)/S,(S-48)/S); back(c,t); icon(c,t); c.restore(); pil(e).resize((px,px),Image.LANCZOS).save(f'{D}/drawable-{q}/cookies_app_icon.png',optimize=False)
            pil(d).convert('RGB').resize((512,512),Image.LANCZOS).save(os.path.join(OUT,'store.png'))
            e=surface(S,S); c=e.getCanvas(); c.clear(0); icon(c,t,S/2,S/2-20,440); pil(e).resize((512,512),Image.LANCZOS).save(os.path.join(OUT,'cookie.png'))
    from logo import CHIPS as C0
    for sh_,ch in [('round',C0)]+[(t['shape'],t['chips']) for _,_,t in ICONS if t['shape']!='round']:
        n='cookies_icon_mono' if sh_=='round' else 'glaze_'+sh_+'_mono'
        open(f'{D}/drawable/{n}.xml','w').write(V+f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n    <!-- A cookie with a bite out of it and its chips cut out, for Android\'s themed icons. -->\n    <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{mono(sh_,ch)}" />\n</vector>\n')
    print(total//1024,'KB'); sys.exit()
if __name__=='__main__':
    n=len(ICONS); cols=6; cell=300; sh=surface(cols*cell+60,((n+cols-1)//cols)*(cell+40)+40); c=sh.getCanvas(); c.clear(skia.ColorSetARGB(255,242,242,247)); f=skia.Font(skia.Typeface.MakeFromFile(os.path.join(os.path.dirname(__file__),'../../app/src/main/res/font/inter_medium.ttf')),23)
    for i,(name,shelf,t) in enumerate(ICONS):
        c.save(); c.translate(30+(i%cols)*cell+35,30+(i//cols)*(cell+40)); k=230/S; c.save(); c.scale(k,k); q=squircle(0,0,S)
        qs=skia.Path(q); qs.offset(0,20); c.drawPath(qs,P(Color4f=col('000000',0.16),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,30)))
        c.save(); c.clipPath(q,True); back(c,t); icon(c,t); c.restore(); c.save(); c.clipPath(q,True); c.drawPath(q,P(Style=skia.Paint.kStroke_Style,StrokeWidth=10,Shader=lin((0,0),(S*0.7,S),[(0,W,0.85),(0.45,W,0.10),(1,W,0.35)]))); c.restore(); c.restore()
        w=f.measureText(name); c.drawString(name,115-w/2,268,f,P(Color4f=col('3C3C43'))); c.restore()
    save(sh,'set.png'); print(n)
