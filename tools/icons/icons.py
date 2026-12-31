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
# Sky's chips are holes the sky shows through: fewer and larger than chocolate ones, to be clear on a small icon.
HOLES=[(-0.36,-0.44,0.185,-18),(-0.58,0.16,0.135,8),(0.06,0.02,0.205,22),(0.55,0.26,0.145,-14),(-0.16,0.56,0.180,14)]
ICONS=[
 # the house icons; Sky, the logo, has Sunflower's sky
 ('Sky','Cookies',T(('C8ECFF','8CCBF5','4C9AE0'),(W,'FAFDFF','E4F0FC'),shape='sky',chips=HOLES)),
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
 # treats
 ('Donut','Treats',T(('FFF3F8','FFD3E6','FFADD0'),('FFE0A8','EFB262','C9802F'),edge='99591A',shadow=('A8406F',0.40),glow='FFF0D0',out='FFE0A8',shape='donut',chips='icing')),
 ('Cream','Treats',T(('EFF4FA','CBD8E8','9DB2CC'),('4A3A36','2E2220','171010'),edge='0A0605',shadow=('24324A',0.45),glow='8A736C',out='7A625A',shape='sandwich',chips='cream',light=0.35)),
 ('Macaron','Treats',T(('F3FFF9','CFF4E2','9FE3C6'),('FFD0E0','FF9DBE','EE6E9C'),edge='C24A78',shadow=('2F7A5E',0.40),out='FFE0EC',shape='macaron',chips='macaron')),
 ('Dipped','Treats',T(('FFF6EA','F6DDBE','E3B98A'),('FFD892','F2AE58','D27E2E'),edge='A35A17',shadow=('7A4A1E',0.42),glow='FFEFCB',out='FFD9A0',chips='dipped')),
 ('JamHeart','Treats',T(('FFF7F2','FFE0D6','FFB9AC'),('FFF0CC','F8D596','E2AA58'),edge='B57A2C',shadow=('A8402C',0.38),glow='FFF9E6',out='FFEBC0',chips='jam')),
 ('Cinnamon','Treats',T(('FFF8EF','F5DFC6','DDB48C'),('F8D3A0','DFA262','B06E34'),edge='7E461A',shadow=('6E4220',0.42),glow='FFEFD6',out='FFDDB0',chips='swirl')),
 ('Waffle','Treats',T(('FFFBEC','FFECB0','FFD565'),('FFDE9A','F0B04E','CC7F22'),edge='96560F',shadow=('8A5A10',0.40),glow='FFF3D2',out='FFE0A0',chips='waffle')),
 ('Rainbow','Treats',T(('FFFFFF','F1F4FF','DCE4FF'),('FFFFFF','FFFFFF','F0F0F8'),edge='8A86B8',shadow=('5A5E9A',0.36),out='FFFFFF',chips='rainbow')),
 # more flavours
 ('Mango','Flavours',T(('FFFBE8','FFE59A','FFBE3D'),('FFE27A','FFAE2B','F07A12'),MILK,edge='B85A06',shadow=('A8600A',0.40),out='FFF0B0')),
 ('Peach','Flavours',T(('FFF6F0','FFDCCB','FFB99C'),('FFDCC4','FFB08A','F2805C'),L('B8492C','8E301A','5E1A0C'),edge='BE5836',shadow=('B0573A',0.36),out='FFE9DC')),
 ('Cherry','Flavours',T(('FFEFF1','FFB9C2','F0617A'),('F0506A','C81E42','860C2A'),L('4A0A1A','30040F','1A0208'),edge='5E0620',shadow=('7A0C2A',0.46),glow='FFA8B4',out='FF8CA0')),
 ('Chai','Flavours',T(('FBF3E8','E9D2B4','C9A274'),('EBC89C','C9965F','94602F'),L('5E3414','42220A','271304'),edge='6A3D14',shadow=('5E3A18',0.44),glow='FFECCF',out='F6D6A8')),
 # more moods
 ('Sunrise','Moods',T(('FFE27A','FF9A5C','F2598A'),GL,hole('A83A4E'),shadow=('9A3A4A',0.38),clear=True,light=0.30)),
 ('Twilight','Moods',T(('F58AB8','7A5BE0','23246E'),GL,hole('241C66'),shadow=('16154A',0.44),clear=True,light=0.22)),
 ('Galaxy','Moods',T(('3A1C6E','150C3A','05030F'),('F0B8FF','8E5CF6','3A2BC0'),L('1C1050','100836','06031A'),edge='2A1A90',shadow=('000000',0.6),glow='FFE8FF',out='7AD0FF',light=0.14,chips='stars')),
 ('Peacock','Moods',T(('2AD6B8','0E8FA8','143A8C'),('A8FFE0','28C7B0','0B6FA0'),L('F2C04A','C98A16','7E5206'),edge='07506E',shadow=('062A4A',0.46),glow='E8FFF6',out='9CF0FF',light=0.25)),
 ('Storm','Moods',T(('7C8EA6','43536B','1C2636'),GL,hole('1E2C44'),shadow=('0E1826',0.46),clear=True,light=0.20)),
 ('Desert','Moods',T(('FFE3B0','EFA65E','B9562E'),('FFE8C4','EFB47A','C97440'),L('8A3A1C','642410','3E1206'),edge='92461E',shadow=('7A3414',0.44),out='FFE6C4',light=0.30)),
 # gems and two more metals
 ('Emerald','Gems',T(('E6FFF2','A6EBC8','4FC48E'),('8CF5C0','1FB877','05633F'),L('D8FFEC','A8F0CC','70D4A4'),edge='034A2E',shadow=('0A5A3A',0.46),glow='E2FFF0',out='7CFFC4',shape='gem',chips='facets')),
 ('Ruby','Gems',T(('FFF0F2','FFC0CA','F2748A'),('FF9AA8','E0193C','7A0420'),L('FFE2E6','FFB8C2','F08898'),edge='5A0218',shadow=('8A0C28',0.46),glow='FFE6EA',out='FF8CA0',shape='gem',chips='facets')),
 ('Sapphire','Gems',T(('EEF4FF','B8CEFF','6E94F2'),('9CC0FF','1F56E0','071F7A'),L('E2ECFF','B4CCFF','86A8F2'),edge='051660',shadow=('0C2478',0.46),glow='E6F0FF',out='8CB4FF',shape='gem',chips='facets')),
 ('Amethyst','Gems',T(('F8F0FF','DCC0FA','AE80E8'),('E0B8FF','9440E0','440C80'),L('F2E4FF','DCBCFF','BA8CF2'),edge='34086A',shadow=('4A1480',0.46),glow='F6EAFF',out='D09CFF',shape='gem',chips='facets')),
 ('Opal','Gems',T(('FFFFFF','F4F2FA','DFE0F0'),('FFFFFF','EFE8F8','CFE6F2'),L('FFFFFF','F2F2FA','D8DCEC'),edge='9AA0C0',shadow=('5A6088',0.34),glow='FFFFFF',out='FFFFFF',shape='gem',chips='opal')),
 ('Copper','Metals',T(('3A2A22','201510','0C0705'),('FFD2B0','D9804A','83401C'),L('5E2C12','3E1A08','220C03'),edge='5E2A0E',shadow=('000000',0.6),glow='FFF0E2',out='FFC49A',light=0.14)),
 ('Titanium','Metals',T(('4A4B50','2A2B2F','121316'),('E4E2DE','A6A39D','615F5B'),L('3A3937','262524','131312'),edge='3E3C39',shadow=('000000',0.6),glow='FFFFFF',out='E8E4DC',light=0.14)),
 # more shapes
 ('Moon','Shapes',T(('3E4C8C','1C2454','0A0E28'),('FFF6D0','F8D878','DCA23A'),L('B8862E','8E621A','5E3E0C'),edge='9A6A1C',shadow=('02041A',0.55),glow='FFFDF0',out='FFF2C0',shape='moon',light=0.16,chips=[(-0.62,0.10,0.115,-18),(-0.42,0.52,0.13,8),(-0.52,-0.36,0.095,22),(0.02,0.74,0.10,-14)])),
 ('Cloud','Shapes',T(('BFE4FF','7CBDF6','3E86E0'),('FFFFFF','F6FAFF','D6E6F8'),L('A8C8EC','86ACDC','6088C0'),edge='7CA2D0',shadow=('1C4A8E',0.38),out='FFFFFF',shape='cloud',chips=[(-0.44,0.16,0.115,-14),(-0.06,-0.20,0.13,12),(0.14,0.26,0.12,-6),(0.50,0.12,0.10,18)])),
 ('Clover','Shapes',T(('F4FFE8','CDF0A4','8FD35C'),('B8F08A','5CC24A','23803A'),L('1E6A2E','124A1E','08300F'),edge='125A26',shadow=('1E6A2A',0.40),out='D8FFB8',shape='clover',chips=[(0,0,0.13,12),(-0.40,-0.40,0.10,-18),(0.40,0.38,0.10,8),(-0.40,0.38,0.095,20)])),
 ('Kitty','Shapes',T(('FFF4E6','FFDDB4','FFB870'),('FFD9A0','F6AE5C','DA7C2C'),edge='A85A16',shadow=('A05A18',0.40),glow='FFF2D6',out='FFE0B0',shape='cat',chips='cat')),
 ('Paw','Shapes',T(('F0F6FF','C8DCFA','94B8F0'),('FFE4BC','F2BC7A','D08A3E'),edge='965A1E',shadow=('2E4E8A',0.38),glow='FFF4DE',out='FFE4BA',chips=[(0.02,0.30,0.30,0),(-0.50,-0.02,0.145,-20),(-0.22,-0.40,0.155,-6),(0.20,-0.42,0.15,8),(0.52,-0.02,0.14,22)])),
 ('Gingerbread','Shapes',T(('E9FBF0','B4E8CC','6CC79E'),('E8A862','C47A38','8E4A1A'),edge='5E2C0A',shadow=('1E5A3E',0.42),glow='FFDCAA',out='FFC68A',shape='ginger',chips='ginger')),
 # more festivals
 ('Halloween','Festivals',T(('4A2A6E','26123E','0C0518'),('FFC060','FF8A1E','D6500A'),L('3A1002','240800','120300'),edge='8E3204',shadow=('000000',0.6),glow='FFE8B0',out='FFC070',shape='pumpkin',chips='pumpkin',light=0.14)),
 ('Eid','Festivals',T(('0E8A6A','075A4A','022A26'),('FFF2C0','F0C65A','B98420'),L('8A5E12','64420A','3E2804'),edge='7E5610',shadow=('011A16',0.55),glow='FFFBE6',out='FFEDB0',shape='eid',light=0.18,chips=[(-0.62,0.14,0.10,-18),(-0.40,0.54,0.115,8),(-0.52,-0.34,0.085,22)])),
 ('Easter','Festivals',T(('FFF8E0','FFE6F0','D8C8FF'),('FFF0F6','FFD0E2','F2A0C4'),edge='C06A94',shadow=('8A5AA0',0.36),out='FFFFFF',shape='egg',chips='egg')),
 # more from nature
 ('Lotus','Nature',T(('E8FFF6','A8E8DA','4FB8B4'),('FFE2F0','FF9CC8','DE4E94'),L('FFE48A','F5BE3A','C98A12'),edge='A82E70',shadow=('0E5A5E',0.42),glow='FFFFFF',out='FFD8EA',shape='lotus',chips=[(0,0.30,0.17,0)])),
 ('Sunflower','Nature',T(('C8ECFF','8CCBF5','4C9AE0'),('FFEE8A','FFC82A','EE9208'),L('8A4E1C','5E300C','361803'),edge='B06A04',shadow=('1E4E86',0.40),glow='FFFBDA',out='FFF0A0',shape='sunflower',chips=[(0,0,0.40,0)])),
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
    if shape in('round','sky'): return cookie(cx,cy,R)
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
    U=lambda a,b: skia.Op(a,b,skia.kUnion_PathOp)
    D=lambda a,b: skia.Op(a,b,skia.kDifference_PathOp)
    def oval(x,y,rx,ry,rot=0):
        o=skia.Path(); o.addOval(skia.Rect(-rx*R,-ry*R,rx*R,ry*R)); m=skia.Matrix(); m.setRotate(rot); m.postTranslate(cx+x*R,cy+y*R); o.transform(m); return o
    if shape=='donut': return D(cookie(cx,cy,R),circle(cx,cy,R*0.27))
    if shape=='sandwich': return cookie(cx-R*0.06,cy-R*0.10,R*0.93)
    if shape=='macaron':
        q=skia.Path(); q.addRRect(skia.RRect.MakeRectXY(skia.Rect(cx-R,cy-R*0.74,cx+R,cy+R*0.74),R*0.66,R*0.62)); return smooth(bitten(q,cx,cy,R,-33,1.16,0.80),R*0.05)
    if shape=='gem':
        for i in range(8):
            t=math.radians(22.5+45*i); q=(cx+R*1.03*math.cos(t),cy+R*1.03*math.sin(t)); p.moveTo(*q) if i==0 else p.lineTo(*q)
        p.close(); return smooth(bitten(smooth(p,R*0.05),cx,cy,R,-45,1.16,0.80),R*0.045)
    if shape in('moon','eid'):
        q=D(circle(cx-R*0.06,cy+R*0.02,R*0.98),circle(cx+R*0.40,cy-R*0.22,R*0.78)); q=smooth(q,R*0.05)
        if shape=='eid':
            st=skia.Path()
            for i in range(10):
                rr=R*(0.33 if i%2==0 else 0.17); t=math.radians(-90+36*i+10); z=(cx+R*0.42+rr*math.cos(t),cy-R*0.26+rr*math.sin(t)); st.moveTo(*z) if i==0 else st.lineTo(*z)
            st.close(); q=U(q,smooth(st,R*0.035))
        return q
    if shape=='cloud':
        q=circle(cx-R*0.50,cy+R*0.16,R*0.44)
        for x,y,r in((-0.10,-0.18,0.56),(0.40,-0.02,0.44),(0.66,0.24,0.36)): q=U(q,circle(cx+x*R,cy+y*R,r*R))
        b=skia.Path(); b.addRRect(skia.RRect.MakeRectXY(skia.Rect(cx-R*0.94,cy+R*0.08,cx+R*1.02,cy+R*0.60),R*0.26,R*0.26)); return smooth(bitten(U(q,b),cx,cy,R,-24,1.10,0.62),R*0.045)
    if shape=='clover':
        q=None
        for a_ in(45,135,225,315):
            h=skia.Path(); u=R*0.52; h.moveTo(0,0); h.cubicTo(-u*0.35,-u*0.55,-u*1.15,-u*0.75,-u*0.98,-u*1.38); h.cubicTo(-u*0.82,-u*1.95,-u*0.12,-u*1.88,0,-u*1.42); h.cubicTo(u*0.12,-u*1.88,u*0.82,-u*1.95,u*0.98,-u*1.38); h.cubicTo(u*1.15,-u*0.75,u*0.35,-u*0.55,0,0); h.close()
            m=skia.Matrix(); m.setRotate(a_); m.postTranslate(cx,cy); h.transform(m); q=h if q is None else U(q,h)
        q=U(q,circle(cx,cy,R*0.24)); return smooth(bitten(q,cx,cy,R,-45,1.14,0.66),R*0.045)
    if shape=='cat':
        q=oval(0,0.10,0.96,0.84)
        for sx in(-1,1):
            e=skia.Path(); e.moveTo(cx+sx*R*0.90,cy+R*0.10); e.lineTo(cx+sx*R*0.80,cy-R*0.98); e.lineTo(cx+sx*R*0.14,cy-R*0.58); e.close(); q=U(q,smooth(e,R*0.07))
        return smooth(q,R*0.05)
    if shape=='ginger':
        q=circle(cx,cy-R*0.58,R*0.43)
        q=U(q,oval(0,0.16,0.40,0.52)); q=U(q,oval(-0.50,0.02,0.42,0.185,-24)); q=U(q,oval(0.50,0.02,0.42,0.185,24)); q=U(q,oval(-0.30,0.72,0.215,0.42,20)); q=U(q,oval(0.30,0.72,0.215,0.42,-20))
        return smooth(q,R*0.055)
    if shape=='pumpkin':
        q=oval(0,0.12,0.50,0.80)
        for x in(-0.34,0.34): q=U(q,oval(x,0.12,0.50,0.76))
        for x in(-0.58,0.58): q=U(q,oval(x,0.14,0.44,0.66))
        st=skia.Path(); st.moveTo(cx-R*0.13,cy-R*0.60); st.cubicTo(cx-R*0.10,cy-R*0.80,cx-R*0.02,cy-R*0.92,cx+R*0.14,cy-R*1.02); st.lineTo(cx+R*0.30,cy-R*0.90); st.cubicTo(cx+R*0.18,cy-R*0.82,cx+R*0.14,cy-R*0.74,cx+R*0.15,cy-R*0.60); st.close()
        return smooth(U(q,st),R*0.035)
    if shape=='egg':
        p.moveTo(cx,cy-R*1.06); p.cubicTo(cx+R*0.56,cy-R*1.06,cx+R*0.86,cy-R*0.18,cx+R*0.86,cy+R*0.24); p.cubicTo(cx+R*0.86,cy+R*0.74,cx+R*0.46,cy+R*1.02,cx,cy+R*1.02); p.cubicTo(cx-R*0.46,cy+R*1.02,cx-R*0.86,cy+R*0.74,cx-R*0.86,cy+R*0.24); p.cubicTo(cx-R*0.86,cy-R*0.18,cx-R*0.56,cy-R*1.06,cx,cy-R*1.06); p.close()
        return smooth(bitten(p,cx,cy,R,-38,0.98,0.72),R*0.05)
    if shape=='lotus':
        q=None
        for a_,l_,w_ in((-78,0.86,0.30),(78,0.86,0.30),(-50,1.02,0.32),(50,1.02,0.32),(-24,1.12,0.33),(24,1.12,0.33),(0,1.20,0.34)):
            h=skia.Path(); l=R*l_*1.30; w=R*w_; h.moveTo(0,0); h.cubicTo(-w*1.25,-l*0.35,-w*1.05,-l*0.72,0,-l); h.cubicTo(w*1.05,-l*0.72,w*1.25,-l*0.35,0,0); h.close()
            m=skia.Matrix(); m.setRotate(a_); m.postTranslate(cx,cy+R*0.66); h.transform(m); q=h if q is None else U(q,h)
        return smooth(U(q,oval(0,0.60,0.46,0.20)),R*0.03)
    if shape=='sunflower':
        q=circle(cx,cy,R*0.62)
        for i in range(14):
            h=skia.Path(); w=R*0.20; l=R*1.10; h.moveTo(0,0); h.cubicTo(-w*1.35,-l*0.55,-w*1.0,-l*0.84,0,-l); h.cubicTo(w*1.0,-l*0.84,w*1.35,-l*0.55,0,0); h.close()
            m=skia.Matrix(); m.setRotate(360/14*i); m.postTranslate(cx,cy); h.transform(m); q=U(q,h)
        return smooth(bitten(q,cx,cy,R,-40,1.18,0.70),R*0.03)
    if shape=='flower':
        p=circle(cx,cy,R*0.62)
        for a in range(-90,270,60): p=skia.Op(p,circle(cx+R*0.63*math.cos(math.radians(a)),cy+R*0.63*math.sin(math.radians(a)),R*0.365),skia.kUnion_PathOp)
        return smooth(bitten(p,cx,cy,R,-45,1.13,0.78),R*0.05)
SPR=['FF4D6D','2EC4B6','FFC02E','5B7CFF','B05CFF','FF8A3D','37C871']
def sprinkle(c,x,y,r,rot,h,sc):
    c.save(); c.translate(x,y); c.rotate(rot); q=skia.Path(); q.addRRect(skia.RRect.MakeRectXY(skia.Rect(-r,-r*0.38,r,r*0.38),r*0.38,r*0.38))
    s=skia.Path(q); s.offset(0,r*0.18); c.drawPath(s,P(Color4f=col('8A5A20',0.5),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,r*0.14)))
    c.drawPath(q,P(Color4f=col(h))); inner(c,q,r*0.14,0,-r*0.12,col('000000',0.28)); inner(c,q,r*0.08,0,r*0.08,col('FFFFFF',0.85)); c.restore()
def lay(c,p,stops,x0,y0,x1,y1,edge,sc,r,lift=True):
    """A layer on the cookie: icing, chocolate, jam. It lies on it, so it has its own shade and its own light."""
    if lift: q=skia.Path(p); q.offset(0,r*0.05); c.drawPath(q,P(Color4f=col(edge,0.45),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,r*0.045)))
    c.drawPath(p,P(Shader=lin((x0,y0),(x1,y1),stops))); inner(c,p,r*0.05,0,-r*0.045,col(edge,0.55)); inner(c,p,r*0.03,r*0.01,r*0.035,col('FFFFFF',0.75))
def line(c,p,w,h,a=1.0,blur=0,cap=True):
    k=dict(Style=skia.Paint.kStroke_Style,StrokeWidth=w,StrokeJoin=skia.Paint.kRound_Join,StrokeCap=skia.Paint.kRound_Cap if cap else skia.Paint.kButt_Cap,Color4f=col(h,a))
    if blur: k['MaskFilter']=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,blur)
    c.drawPath(p,P(**k))
def curve(pts,close=False):
    p=skia.Path(); n=len(pts); g=lambda i: pts[i%n] if close else pts[max(0,min(n-1,i))]
    p.moveTo(*pts[0])
    for i in range(n if close else n-1):
        a,b,d,e=g(i-1),g(i),g(i+1),g(i+2); p.cubicTo(b[0]+(d[0]-a[0])/6,b[1]+(d[1]-a[1])/6,d[0]-(e[0]-b[0])/6,d[1]-(e[1]-b[1])/6,*d)
    if close: p.close()
    return p
def ring(cx,cy,r,wave,n,ph=0): return curve([(cx+(r+wave*math.sin(n*a+ph))*math.cos(a),cy+(r+wave*math.sin(n*a+ph))*math.sin(a)) for a in [2*math.pi*i/90 for i in range(90)]],True)
def heart(cx,cy,u):
    p=skia.Path(); y=cy; p.moveTo(cx,y-u*0.50); p.cubicTo(cx-u*0.20,y-u*0.98,cx-u*1.04,y-u*0.98,cx-u*1.04,y-u*0.28); p.cubicTo(cx-u*1.04,y+u*0.26,cx-u*0.42,y+u*0.62,cx,y+u*0.98)
    p.cubicTo(cx+u*0.42,y+u*0.62,cx+u*1.04,y+u*0.26,cx+u*1.04,y-u*0.28); p.cubicTo(cx+u*1.04,y-u*0.98,cx+u*0.20,y-u*0.98,cx,y-u*0.50); p.close(); return p
def star4(c,x,y,r,h='FFFFFF',a=1.0):
    p=skia.Path(); p.moveTo(x,y-r); p.quadTo(x+r*0.10,y-r*0.10,x+r,y); p.quadTo(x+r*0.10,y+r*0.10,x,y+r); p.quadTo(x-r*0.10,y+r*0.10,x-r,y); p.quadTo(x-r*0.10,y-r*0.10,x,y-r); p.close(); c.drawPath(p,P(Color4f=col(h,a)))
SPOTS=[(-0.42,-0.58,30),(-0.05,-0.66,-35),(-0.70,-0.18,75),(-0.30,-0.20,-15),(0.10,-0.28,60),(-0.58,0.26,-40),(-0.12,0.14,20),(0.32,0.10,-70),(0.66,0.22,15),(-0.34,0.58,65),(0.06,0.50,-20),(0.44,0.52,40),(-0.02,0.82,5),(0.32,0.80,-50)]
def deco(kind):
    """What lies on the cookie: (its chips, what's under it, what's on it)."""
    def at(cx,cy,R): return lambda x,y: (cx+x*R,cy+y*R)
    if kind=='sprinkles': return [],None,lambda c,t,cx,cy,R,sc: [sprinkle(c,cx+x*R,cy+y*R,R*0.112,ro,SPR[i%7],R/330) for i,(x,y,ro) in enumerate(SPOTS)]
    if kind=='icing':
        def on(c,t,cx,cy,R,sc):
            p=skia.Op(ring(cx,cy,R*0.80,R*0.045,9),ring(cx,cy,R*0.395,R*0.03,7,1.2),skia.kDifference_PathOp)
            p=skia.Op(p,smooth(bitten(circle(cx,cy,R*2),cx,cy,R,-43,1.02,1.28),R*0.02),skia.kIntersect_PathOp)
            lay(c,p,L('FFC4E0','FF86BE','F0559C'),cx-R*0.4,cy-R*0.8,cx+R*0.4,cy+R*0.8,'B02868',sc,R)
            for i,(x,y,ro) in enumerate([(-0.55,-0.32,30),(-0.22,-0.60,-30),(-0.62,0.10,80),(-0.44,0.44,-20),(-0.06,0.62,50),(0.34,0.52,-50),(0.60,0.18,10),(-0.36,-0.02,-60),(0.12,-0.58,70),(0.20,0.72,0),(0.54,-0.06,-80)]): sprinkle(c,cx+x*R,cy+y*R,R*0.095,ro,['FFFFFF','FFD84D','5BC8FF','7DDB6A','B07BFF','FFFFFF'][i%6],R/330)
        return [],None,on
    if kind=='cream':
        def under(c,t,cx,cy,R,sc):
            b=cookie(cx+R*0.09,cy+R*0.17,R*0.93); s_=skia.Path(b); s_.offset(0,R*0.14); c.drawPath(s_,P(Color4f=col(t['shadow'][0],0.45),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,R*0.11)))
            c.drawPath(b,P(Shader=lin((cx,cy-R),(cx,cy+R),t['body']))); inner(c,b,R*0.06,0,-R*0.05,col('000000',0.6)); inner(c,b,R*0.02,-R*0.01,R*0.02,col('B8A49C',0.5))
            w=cookie(cx+R*0.015,cy+R*0.045,R*0.915); lay(c,w,L('FFF0F4','FFC9D8','F096B4'),cx,cy-R,cx,cy+R,'8A6A4A',sc,R)
        def on(c,t,cx,cy,R,sc):
            x0,y0=cx-R*0.06,cy-R*0.10
            o=circle(x0,y0,R*0.70); line(c,o,R*0.022,'000000',0.55); o.offset(R*0.008,R*0.012); line(c,o,R*0.010,'D8C4BA',0.35)
            h=heart(x0,y0+R*0.01,R*0.34); line(c,h,R*0.050,'000000',0.55); h.offset(R*0.010,R*0.014); line(c,h,R*0.018,'E0CCC2',0.42)
            o=circle(x0,y0,R*0.82); line(c,o,R*0.014,'000000',0.45); o.offset(R*0.006,R*0.010); line(c,o,R*0.007,'D8C4BA',0.30)
        return [],under,on
    if kind=='macaron':
        def on(c,t,cx,cy,R,sc):
            for sy in(-1,1):
                for i in range(23):
                    x=cx-R*1.02+R*2.04*i/22; q=circle(x,cy+sy*R*0.185+R*0.015*math.sin(i*2.1),R*0.072); c.drawPath(q,P(Shader=lin((x,cy+sy*R*0.185-R*0.07),(x,cy+sy*R*0.185+R*0.07),L('FFC6DA','E8769F')))); inner(c,q,R*0.018,0,-R*0.018,col('A83464',0.5))
            q=skia.Path(); q.addRect(skia.Rect(cx-R*1.1,cy-R*0.135,cx+R*1.1,cy+R*0.135)); c.drawPath(q,P(Shader=lin((cx,cy-R*0.14),(cx,cy+R*0.14),L('FFFDF6','FFF2DC','F0D8B4')))); inner(c,q,R*0.035,0,R*0.035,col('B46A4A',0.45))
            for x,y,r in((-0.52,-0.50,0.022),(-0.20,-0.58,0.016),(0.02,-0.42,0.020),(-0.66,-0.34,0.014),(0.30,-0.34,0.016),(-0.34,-0.36,0.014),(-0.10,0.46,0.018),(0.36,0.50,0.014),(-0.52,0.44,0.016),(0.62,0.36,0.018)): c.drawCircle(cx+x*R,cy+y*R,r*R,P(Color4f=col('C04A7C',0.55)))
        return [],None,on
    if kind=='dipped':
        def on(c,t,cx,cy,R,sc):
            pts=[(cx-R*1.3,cy+R*0.30),(cx-R*0.92,cy+R*0.10),(cx-R*0.62,cy+R*0.24),(cx-R*0.34,cy+R*0.02),(cx-R*0.04,cy+R*0.10),(cx+R*0.22,cy-R*0.16),(cx+R*0.52,cy-R*0.06),(cx+R*0.80,cy-R*0.26),(cx+R*1.3,cy-R*0.30)]
            p=curve(pts); p.lineTo(cx+R*1.4,cy+R*1.4); p.lineTo(cx-R*1.4,cy+R*1.4); p.close(); lay(c,p,L('8A5230','5A2E16','2E1408'),cx-R*0.3,cy,cx+R*0.4,cy+R,'240E04',sc,R)
            z=curve([(cx-R*0.78,cy+R*0.50),(cx-R*0.42,cy+R*0.34),(cx-R*0.50,cy+R*0.66),(cx-R*0.06,cy+R*0.34),(cx-R*0.14,cy+R*0.78),(cx+R*0.30,cy+R*0.28),(cx+R*0.22,cy+R*0.76),(cx+R*0.62,cy+R*0.22),(cx+R*0.62,cy+R*0.58)]); line(c,z,R*0.060,'1A0A04',0.35,R*0.02); line(c,z,R*0.048,'FFF4E0')
        return [(-0.33,-0.50,0.158,-18),(-0.62,-0.10,0.115,8),(0.02,-0.34,0.135,22)],None,on
    if kind=='jam':
        def on(c,t,cx,cy,R,sc):
            for i in range(18):
                a=2*math.pi*i/18+0.1; q=circle(cx+R*0.86*math.cos(a),cy+R*0.86*math.sin(a),R*0.050); c.drawPath(q,P(Color4f=col('A8702A',0.38))); inner(c,q,R*0.012,0,-R*0.014,col('FFFFFF',0.7))
            h=heart(cx-R*0.02,cy+R*0.02,R*0.52); g=heart(cx-R*0.02,cy+R*0.02,R*0.585); c.drawPath(g,P(Color4f=col('B07A34',0.50),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,R*0.03)))
            c.drawPath(h,P(Shader=lin((cx-R*0.3,cy-R*0.5),(cx+R*0.3,cy+R*0.5),L('FF6A7A','E01838','8E0420')))); inner(c,h,R*0.06,0,R*0.05,col('5A0010',0.6)); inner(c,h,R*0.05,0,-R*0.05,col('FFB0B8',0.7))
            c.drawOval(skia.Rect(cx-R*0.44,cy-R*0.34,cx-R*0.12,cy-R*0.14),P(Color4f=col('FFFFFF',0.55),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,R*0.025)))
        return [],None,on
    if kind=='swirl':
        def on(c,t,cx,cy,R,sc):
            pts=[]
            for i in range(150):
                a=i/149*2*math.pi*3.15; r=R*(0.05+0.86*i/149); pts.append((cx+r*math.cos(a+2.4),cy+r*math.sin(a+2.4)))
            q=curve(pts); line(c,q,R*0.13,'5E2C0C',0.55,R*0.03); line(c,q,R*0.095,'7A3C14'); q.offset(-R*0.012,-R*0.020); line(c,q,R*0.030,'E8A868',0.45,R*0.010)
            z=curve([(cx-R*0.95,cy-R*0.18),(cx-R*0.45,cy-R*0.46),(cx-R*0.62,cy+R*0.16),(cx-R*0.02,cy-R*0.34),(cx-R*0.20,cy+R*0.42),(cx+R*0.38,cy-R*0.10),(cx+R*0.16,cy+R*0.62),(cx+R*0.70,cy+R*0.16),(cx+R*0.62,cy+R*0.62)]); s_=skia.Path(z); s_.offset(0,R*0.03); line(c,s_,R*0.085,'5E2C0C',0.45,R*0.02); line(c,z,R*0.075,'FFFBF2'); z.offset(-R*0.006,-R*0.014); line(c,z,R*0.022,'FFFFFF')
        return [],None,on
    if kind=='waffle':
        def on(c,t,cx,cy,R,sc):
            g=R*0.375; w=g*0.70
            c.save(); c.rotate(-8,cx,cy)
            for i in range(-3,4):
                for k in range(-3,4):
                    x,y=cx+i*g,cy+k*g; q=skia.Path(); q.addRRect(skia.RRect.MakeRectXY(skia.Rect(x-w/2,y-w/2,x+w/2,y+w/2),w*0.24,w*0.24)); c.drawPath(q,P(Shader=lin((x,y-w/2),(x,y+w/2),L('A85E14','CC8226')))); inner(c,q,w*0.12,w*0.02,w*0.13,col('5E2C04',0.75)); inner(c,q,w*0.05,0,-w*0.06,col('FFE8B0',0.85))
            c.restore()
            b=skia.Path(); b.addRRect(skia.RRect.MakeRectXY(skia.Rect(-R*0.25,-R*0.21,R*0.25,R*0.21),R*0.075,R*0.075)); m=skia.Matrix(); m.setRotate(16); m.postTranslate(cx-R*0.04,cy+R*0.02); b.transform(m)
            y_=ring(cx-R*0.03,cy+R*0.07,R*0.40,R*0.045,5,0.6); c.drawPath(y_,P(Shader=lin((cx,cy-R*0.4),(cx,cy+R*0.5),[(0,'E89A20',0.92),(1,'A85206',0.95)]))); inner(c,y_,R*0.04,0,R*0.03,col('FFE09A',0.7)); lay(c,b,L('FFFBD0','FFE978','F2C73A'),cx,cy-R*0.2,cx,cy+R*0.25,'8A5206',sc,R)
        return [],None,on
    if kind=='rainbow':
        def on(c,t,cx,cy,R,sc):
            hs=['FF5A6E','FF9A3D','FFD84A','5FD07A','4DB2FF','8F78F5']; o=(cx-R*0.10,cy+R*0.98)
            for i,h in enumerate(hs):
                q=circle(o[0],o[1],R*(1.72-0.215*i)); c.drawPath(q,P(Color4f=col(h))); inner(c,q,R*0.03,0,R*0.022,col('FFFFFF',0.55))
            q=circle(o[0],o[1],R*0.43); c.drawPath(q,P(Color4f=col('FFFFFF'))); inner(c,q,R*0.05,0,R*0.03,col('8F78F5',0.35))
        return [(-0.20,0.80,0.12,10),(0.18,0.78,0.10,-14)],None,on
    if kind in('facets','opal'):
        def on(c,t,cx,cy,R,sc):
            if kind=='opal':
                for x,y,r,h,a in((-0.45,-0.35,0.75,'FFB8DC',0.75),(0.50,-0.10,0.70,'9AF0E4',0.75),(-0.20,0.62,0.72,'BBA8FF',0.70),(0.42,0.66,0.55,'FFE79A',0.75),(0.10,-0.80,0.50,'A8D8FF',0.70)): c.drawCircle(cx+x*R,cy+y*R,r*R,P(Shader=rad((cx+x*R,cy+y*R),r*R,[(0,h,a),(1,h,0)])))
            O=[(cx+R*1.03*math.cos(math.radians(22.5+45*i)),cy+R*1.03*math.sin(math.radians(22.5+45*i))) for i in range(8)]; I=[(cx+R*0.58*math.cos(math.radians(45*i)),cy+R*0.58*math.sin(math.radians(45*i))) for i in range(8)]
            sh=[-0.30,-0.36,-0.20,0.16,0.42,0.50,0.22,-0.10]
            for i in range(8):
                for pts,k in(((O[i-1],O[i],I[i]),sh[i]),((O[i],I[i],I[(i+1)%8]),(sh[i]+sh[(i+1)%8])/2*0.6)):
                    p=skia.Path(); p.moveTo(*pts[0]); [p.lineTo(*z) for z in pts[1:]]; p.close(); k=k*(0.7 if kind=='opal' else 1); c.drawPath(p,P(Color4f=col('FFFFFF' if k>0 else '000000',abs(k)))); line(c,p,R*0.010,'FFFFFF',0.30)
            T_=skia.Path(); T_.moveTo(*I[0]); [T_.lineTo(*z) for z in I[1:]]; T_.close(); c.drawPath(T_,P(Shader=lin((cx-R*0.5,cy-R*0.5),(cx+R*0.5,cy+R*0.5),[(0,'FFFFFF',0.42),(0.5,'FFFFFF',0.02),(1,'FFFFFF',0.20)]))); line(c,T_,R*0.014,'FFFFFF',0.55)
            for x,y,r in((-0.62,-0.52,0.15),(0.40,0.62,0.10)): star4(c,cx+x*R,cy+y*R,r*R)
        return [(-0.20,-0.24,0.115,-18),(0.16,0.02,0.13,14),(-0.16,0.26,0.11,10)],None,on
    if kind=='stars':
        def on(c,t,cx,cy,R,sc):
            for x,y,r in((-0.72,-0.30,0.07),(-0.05,-0.42,0.06),(0.26,0.36,0.08),(-0.50,0.72,0.06),(0.74,0.42,0.05),(-0.36,0.18,0.05)): star4(c,cx+x*R,cy+y*R,r*R*1.5,a=0.95)
            for x,y in((-0.15,-0.80),(-0.82,0.10),(0.10,0.24),(0.60,0.62),(-0.04,0.80),(-0.62,-0.62),(0.36,-0.16)): c.drawCircle(cx+x*R,cy+y*R,R*0.018,P(Color4f=col('FFFFFF',0.9)))
        return None,None,on
    if kind=='cat':
        def on(c,t,cx,cy,R,sc):
            for sx in(-1,1):
                e=skia.Path(); e.moveTo(cx+sx*R*0.74,cy-R*0.40); e.lineTo(cx+sx*R*0.715,cy-R*0.72); e.lineTo(cx+sx*R*0.44,cy-R*0.56); e.close(); e=smooth(e,R*0.03); c.drawPath(e,P(Color4f=col('FF9DB0',0.9))); inner(c,e,R*0.03,0,R*0.03,col('A83A4E',0.5))
                for k in(-1,0,1):
                    q=curve([(cx+sx*R*0.46,cy+R*(0.32+0.07*k)),(cx+sx*R*0.70,cy+R*(0.29+0.10*k)),(cx+sx*R*0.90,cy+R*(0.30+0.13*k))]); line(c,q,R*0.022,'7A3E10',0.75)
            n=skia.Path(); n.moveTo(cx-R*0.085,cy+R*0.20); n.lineTo(cx+R*0.085,cy+R*0.20); n.lineTo(cx,cy+R*0.30); n.close(); n=smooth(n,R*0.02); c.drawPath(n,P(Color4f=col('F2647E'))); inner(c,n,R*0.02,0,R*0.02,col('FFFFFF',0.7))
            q=curve([(cx-R*0.18,cy+R*0.40),(cx-R*0.08,cy+R*0.46),(cx,cy+R*0.36),(cx+R*0.08,cy+R*0.46),(cx+R*0.18,cy+R*0.40)]); line(c,q,R*0.030,'6A300C',0.9)
        return [(-0.38,0.00,0.145,0),(0.38,0.00,0.145,0),(0.02,-0.50,0.10,14)],None,on
    if kind=='ginger':
        def on(c,t,cx,cy,R,sc):
            W_='FFFDF6'
            def ice(pts,w=0.040): q=curve([(cx+x*R,cy+y*R) for x,y in pts]); s_=skia.Path(q); s_.offset(0,R*0.018); line(c,s_,R*w*1.2,'4A1E06',0.45,R*0.012); line(c,q,R*w,W_)
            ice([(-0.17,-0.46),(-0.09,-0.39),(0.0,-0.37),(0.09,-0.39),(0.17,-0.46)])
            for sx in(-1,1):
                ice([(sx*0.72,-0.14),(sx*0.68,-0.03),(sx*0.77,0.06),(sx*0.72,0.16)]); ice([(sx*0.18,0.86),(sx*0.28,0.80),(sx*0.38,0.88),(sx*0.50,0.82)])
            for x,y,r,h in((-0.16,-0.64,0.062,'3A1404'),(0.16,-0.64,0.062,'3A1404'),(0,-0.02,0.075,'E8344E'),(0,0.22,0.075,'3FBF6A'),(0,0.46,0.075,'E8344E')):
                q=circle(cx+x*R,cy+y*R,r*R); s_=skia.Path(q); s_.offset(0,R*0.015); c.drawPath(s_,P(Color4f=col('3A1404',0.5),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,R*0.012))); c.drawPath(q,P(Color4f=col(h))); inner(c,q,R*0.018,R*0.006,R*0.018,col('FFFFFF',0.75))
        return [],None,on
    if kind=='pumpkin':
        def on(c,t,cx,cy,R,sc):
            for x,b in((-0.72,-0.34),(-0.36,-0.17),(0.36,0.17),(0.72,0.34)): q=curve([(cx+x*R*0.42,cy-R*0.62),(cx+(x+b*0.45)*R,cy+R*0.10),(cx+x*R*0.52,cy+R*0.84)]); line(c,q,R*0.045,'A83C04',0.42,R*0.022)
            st=skia.Path(); st.addRect(skia.Rect(cx-R*0.3,cy-R*1.2,cx+R*0.5,cy-R*0.62)); c.save(); c.clipPath(st,True); c.drawRect(skia.Rect(cx-R,cy-R*1.2,cx+R,cy-R*0.62),P(Shader=lin((cx,cy-R),(cx,cy-R*0.6),L('9AD05A','4A8A2A')))); c.restore()
            def cut(pts): p=skia.Path(); p.moveTo(cx+pts[0][0]*R,cy+pts[0][1]*R); [p.lineTo(cx+x*R,cy+y*R) for x,y in pts[1:]]; p.close(); p=smooth(p,R*0.018); c.drawPath(p,P(Shader=lin((cx,cy-R*0.3),(cx,cy+R*0.6),L('5A1C00','2A0A00')))); inner(c,p,R*0.05,0,-R*0.05,col('FFD24A',0.95)); inner(c,p,R*0.02,0,R*0.02,col('5A1A00',0.8))
            cut([(-0.52,0.06),(-0.34,-0.24),(-0.16,0.06)]); cut([(0.52,0.06),(0.34,-0.24),(0.16,0.06)]); cut([(-0.08,0.24),(0,0.10),(0.08,0.24)])
            cut([(-0.58,0.30),(-0.36,0.40),(-0.28,0.32),(-0.18,0.43),(0,0.45),(0.12,0.44),(0.20,0.34),(0.30,0.41),(0.58,0.30),(0.42,0.58),(0.20,0.68),(0.12,0.58),(0,0.70),(-0.20,0.68),(-0.42,0.58)])
        return [],None,on
    if kind=='egg':
        def on(c,t,cx,cy,R,sc):
            def zig(y,h,w,amp,n=9): q=curve([(cx-R*1.0+R*2.0*i/n,cy+y*R+(amp*R if i%2 else -amp*R)) for i in range(n+1)]); s_=skia.Path(q); s_.offset(0,R*0.02); line(c,s_,R*w,'B05A84',0.30,R*0.015); line(c,q,R*w,h)
            zig(-0.42,'FFFFFF',0.085,0.055); zig(0.62,'FFE36A',0.10,0.055)
            q=skia.Path(); q.addRect(skia.Rect(cx-R,cy-R*0.18,cx+R,cy+R*0.34)); c.drawPath(q,P(Shader=lin((cx,cy-R*0.2),(cx,cy+R*0.35),L('A8E6FF','6CC4F5')))); inner(c,q,R*0.03,0,R*0.025,col('FFFFFF',0.7))
            for x in(-0.62,-0.31,0,0.31,0.62):
                for k in range(5): a=math.radians(72*k-90); c.drawCircle(cx+x*R+R*0.062*math.cos(a),cy+R*0.08+R*0.062*math.sin(a),R*0.050,P(Color4f=col('FFFFFF')))
                c.drawCircle(cx+x*R,cy+R*0.08,R*0.040,P(Color4f=col('FFC83A')))
            for x in(-0.3,0,0.3): c.drawCircle(cx+x*R,cy-R*0.70,R*0.045,P(Color4f=col('B79BFF')))
        return [],None,on
    return (kind if isinstance(kind,list) else None),None,None
def petals(shape):
    def lotus(c,t,cx,cy,R,sc):
        for a_,l_,w_ in((-78,0.86,0.30),(78,0.86,0.30),(-50,1.02,0.32),(50,1.02,0.32),(-24,1.12,0.33),(24,1.12,0.33),(0,1.20,0.34)):
            h=skia.Path(); l=R*l_*1.30; w=R*w_; h.moveTo(0,0); h.cubicTo(-w*1.25,-l*0.35,-w*1.05,-l*0.72,0,-l); h.cubicTo(w*1.05,-l*0.72,w*1.25,-l*0.35,0,0); h.close(); m=skia.Matrix(); m.setRotate(a_); m.postTranslate(cx,cy+R*0.66); h.transform(m)
            c.drawPath(h,P(Color4f=col('8E1E5A',0.40),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,R*0.05))); c.drawPath(h,P(Shader=lin((cx,cy-R*0.9),(cx,cy+R*0.8),L('FFF2F8','FFA8D0','DE4A92')))); inner(c,h,R*0.03,R*0.01,R*0.025,col('FFFFFF',0.9)); inner(c,h,R*0.04,0,-R*0.03,col('A82468',0.35))
        chip(c,t,cx,cy+R*0.44,R*0.15,0,sc,False)
    def sun(c,t,cx,cy,R,sc):
        for i in range(14):
            h=skia.Path(); w=R*0.20; l=R*1.10; h.moveTo(0,0); h.cubicTo(-w*1.35,-l*0.55,-w*1.0,-l*0.84,0,-l); h.cubicTo(w*1.0,-l*0.84,w*1.35,-l*0.55,0,0); h.close(); m=skia.Matrix(); m.setRotate(360/14*(i*5%14)); m.postTranslate(cx,cy); h.transform(m)
            c.drawPath(h,P(Color4f=col('9A5200',0.38),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,R*0.035))); c.drawPath(h,P(Shader=rad((cx,cy),R*1.1,L('F29A10','FFC528','FFE878')))); inner(c,h,R*0.022,R*0.008,R*0.02,col('FFFFFF',0.75))
        q=circle(cx,cy,R*0.43); lay(c,q,L('9A5A24','6A3810','3E1E06'),cx,cy-R*0.4,cx,cy+R*0.4,'4A2404',sc,R)
        for i in range(60):
            a=i*2.39996; r=R*0.39*math.sqrt(i/60); c.drawCircle(cx+r*math.cos(a),cy+r*math.sin(a),R*0.017,P(Color4f=col('2A1002' if i%3 else 'E8A850',0.8)))
    return dict(lotus=lotus,sunflower=sun).get(shape)
def sky(c,cx,cy,R):
    """A white cookie with the sky in its holes, which are filled with it: so the logo is the same on any page, and in the
    game, where it rolls over white and black. Its shades are the sky's own blue, none is grey."""
    whole=cookie(cx,cy,R); ck=whole; sc=R/330
    for x,y,r,rot in HOLES:
        q=squircle(-r*R,-r*R,2*r*R,2.35); m=skia.Matrix(); m.setScale(1.06,0.94); m.postRotate(rot); m.postTranslate(cx+x*R,cy+y*R); q.transform(m); ck=skia.Op(ck,q,skia.kDifference_PathOp)
    for dy,bl,k in((46*sc,40*sc,0.36),(12*sc,10*sc,0.26)):
        s=skia.Path(whole); s.offset(0,dy); c.save(); c.clipPath(whole,skia.ClipOp.kDifference,True); c.drawPath(s,P(Color4f=col('1E4E86',k),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,bl))); c.restore()
    # The cookie's shade falls into the holes from above.
    holes=skia.Op(whole,ck,skia.kDifference_PathOp); c.drawPath(holes,P(Shader=lin((cx-R*0.5,cy-R*0.7),(cx+R*0.5,cy+R*0.8),L('7DB8EE','4F98E0'))))
    inner(c,holes,20*sc,0,16*sc,col('14508F',0.5)); inner(c,holes,4*sc,0,4*sc,col('14508F',0.3))
    c.drawPath(ck,P(Shader=lin((cx-R*0.35,cy-R*0.9),(cx+R*0.35,cy+R),L(W,'FAFDFF','E4F0FC'))))
    inner(c,ck,22*sc,0,-16*sc,col('8CBDEB',0.30)); inner(c,ck,5*sc,0,-4*sc,col('7FB4E6',0.30)); inner(c,ck,4*sc,1*sc,4*sc,col(W))
def icon(c,t,cx=S/2,cy=S/2+6,R=376):
    if t['shape']=='sky': sky(c,cx,cy,R*0.955); return
    THEMES['_']=dict(t); import logo
    keep=(logo.cookie,logo.CHIPS); logo.cookie=lambda x,y,r: body(t['shape'],x,y,r)
    chips,under,on=deco(t['chips'])
    if petals(t['shape']): chips,on=[],petals(t['shape'])
    if chips is not None: logo.CHIPS=chips
    logo.UNDER,logo.DECO=under,on
    # the light that leaves the glass takes the cookie's own colour
    draw(c,t,cx,cy,R,t['clear'])
    logo.cookie,logo.CHIPS=keep; logo.UNDER=logo.DECO=None
def back(c,t):
    c.drawRect(skia.Rect(0,0,S,S),P(Shader=lin((S*0.2,0),(S*0.8,S),t['bg'])))
    c.drawRect(skia.Rect(0,0,S,S),P(Shader=rad((S*0.28,S*0.10),S*0.85,[(0,W,t['light']),(1,W,0)])))
LABEL={'DoubleChoc':'Double Chocolate','MintChip':'Mint Chip','RedVelvet':'Red Velvet','RoseGold':'Rose Gold'}
def pil(sf):
    from PIL import Image
    im=sf.makeImageSnapshot(); return Image.frombytes('RGBA',(im.width(),im.height()),im.tobytes(colorType=skia.kRGBA_8888_ColorType) if False else im.toarray(colorType=skia.kRGBA_8888_ColorType).tobytes())
def flat(name,t):
    """The name of an icon's drawing for Android's themed icons. Icons with the same cookie share one."""
    if t['shape']!='round': return t['shape']
    return t['chips'] if t['chips'] in('dipped','jam','swirl','waffle','rainbow') else 'paw' if name=='Paw' else 'round'
def mono(t):
    """The cookie as one flat shape with its chips or its icing cut out, in a 108 by 108 drawing."""
    from logo import CHIPS as C0
    R=376; o=S/2; k=108/1536; shape,kind=t['shape'],t['chips']; at=lambda x,y: (o+x*R,o+y*R); cut=skia.Path(); full=body(shape,o,o,R)
    def dot(x,y,r):
        nonlocal cut; cut=skia.Op(cut,circle(*at(x,y),r*R),skia.kUnion_PathOp)
    def groove(p,w):
        nonlocal cut; q=skia.Path(); skia.Paint(Style=skia.Paint.kStroke_Style,StrokeWidth=w*R,StrokeCap=skia.Paint.kRound_Cap,StrokeJoin=skia.Paint.kRound_Join).getFillPath(p,q); cut=skia.Op(cut,skia.Simplify(q),skia.kUnion_PathOp)
    def run(pts,w): groove(curve([at(*z) for z in pts]),w)
    def box(x0,y0,x1,y1):
        nonlocal cut; q=skia.Path(); q.addRect(skia.Rect(*at(x0,y0),*at(x1,y1))); cut=skia.Op(cut,q,skia.kUnion_PathOp)
    if kind=='icing': [run([(0.60*math.cos(a)-0.07*math.cos(b),0.60*math.sin(a)-0.07*math.sin(b)),(0.60*math.cos(a)+0.07*math.cos(b),0.60*math.sin(a)+0.07*math.sin(b))],0.09) for a,b in [(math.radians(v),math.radians(v*1.7+30)) for v in(20,70,120,170,220,265)]]
    elif kind=='cream':
        full=skia.Op(skia.Op(cookie(o+R*0.09,o+R*0.17,R*0.93),cookie(o-R*0.02,o-R*0.02,R*0.95),skia.kDifference_PathOp),full,skia.kUnion_PathOp); groove(heart(o-R*0.06,o-R*0.09,R*0.34),0.07)
    elif kind=='macaron': box(-1.1,-0.17,1.1,-0.09); box(-1.1,0.09,1.1,0.17)
    elif kind=='dipped': run([(-1.3,0.30),(-0.92,0.10),(-0.62,0.24),(-0.34,0.02),(-0.04,0.10),(0.22,-0.16),(0.52,-0.06),(0.80,-0.26),(1.3,-0.30)],0.07); dot(-0.33,-0.50,0.15); dot(-0.62,-0.10,0.11); dot(0.02,-0.34,0.13)
    elif kind=='jam': cut=heart(o,o+R*0.02,R*0.52)
    elif kind=='swirl': groove(curve([(o+R*(0.05+0.80*i/109)*math.cos(i/109*2*math.pi*2.6+2.4),o+R*(0.05+0.80*i/109)*math.sin(i/109*2*math.pi*2.6+2.4)) for i in range(110)]),0.10)
    elif kind=='waffle':
        for a in range(-2,3):
            for b in range(-2,3):
                q=skia.Path(); w=0.125*R; q.addRRect(skia.RRect.MakeRectXY(skia.Rect(-w,-w,w,w),w*0.4,w*0.4)); m=skia.Matrix(); m.setTranslate(a*0.40*R,b*0.40*R); m.postRotate(-8); m.postTranslate(o,o); q.transform(m); cut=skia.Op(cut,q,skia.kUnion_PathOp)
    elif kind=='rainbow': [groove(circle(o-R*0.10,o+R*0.98,R*r),0.07) for r in(1.50,1.14,0.78)]
    elif kind in('facets','opal'):
        I=[(0.56*math.cos(math.radians(45*i)),0.56*math.sin(math.radians(45*i))) for i in range(8)]; p=skia.Path(); p.addPoly([skia.Point(*at(*z)) for z in I],True); groove(p,0.06)
        for i in range(8): p=skia.Path(); p.moveTo(*at(*I[i])); a=math.radians(45*i); p.lineTo(*at(1.05*math.cos(a),1.05*math.sin(a))); groove(p,0.06)
    elif kind=='cat': dot(-0.38,0,0.13); dot(0.38,0,0.13); dot(0,0.24,0.07); [run([(x*0.50,0.32+0.07*q),(x*0.92,0.30+0.13*q)],0.045) for x in(-1,1) for q in(-1,1)]
    elif kind=='ginger': dot(-0.16,-0.64,0.07); dot(0.16,-0.64,0.07); run([(-0.17,-0.46),(0,-0.37),(0.17,-0.46)],0.06); [dot(0,y,0.08) for y in(-0.02,0.22,0.46)]
    elif kind=='pumpkin':
        for z in([(-0.52,0.06),(-0.34,-0.24),(-0.16,0.06)],[(0.52,0.06),(0.34,-0.24),(0.16,0.06)],[(-0.58,0.30),(-0.36,0.40),(-0.28,0.32),(-0.18,0.43),(0.12,0.44),(0.20,0.34),(0.30,0.41),(0.58,0.30),(0.42,0.58),(0.20,0.68),(0.12,0.58),(0,0.70),(-0.20,0.68),(-0.42,0.58)]):
            p=skia.Path(); p.addPoly([skia.Point(*at(*q)) for q in z],True); cut=skia.Op(cut,smooth(p,R*0.018),skia.kUnion_PathOp)
    elif kind=='egg': [run([(-1+2*i/9,y+(0.055 if i%2 else -0.055)) for i in range(10)],0.08) for y in(-0.36,0.52)]; [dot(x,0.08,0.09) for x in(-0.5,-0.17,0.17,0.5)]
    elif shape=='lotus': dot(0,0.44,0.13); [run([(0,0.40),(x*0.55,-0.10),(x,-0.42)],0.05) for x in(-0.34,0.34)]; [run([(0,0.44),(x*0.55,0.20),(x,0.02)],0.05) for x in(-0.80,0.80)]
    elif shape=='sunflower': groove(circle(o,o,R*0.46),0.08)
    else: [dot(x,y,r*0.95) for x,y,r,_ in (kind if isinstance(kind,list) else C0)]
    ps=[skia.Op(full,cut,skia.kDifference_PathOp)]; ps[0].setFillType(skia.PathFillType.kEvenOdd)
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
def plain(box,r):
    """The logo as one flat shape in a [box] wide drawing, [r] from its middle to its edge."""
    ck=cookie(0,0,400.0); m=skia.PathMeasure(ck,True); parts=[]
    def ring(pts): parts.append('M'+' L'.join('%.2f,%.2f'%(box/2+x*r/400,box/2+y*r/400) for x,y in pts)+' Z')
    n=132; pts=[]
    for j in range(n):
        q=m.getPosTan(m.getLength()*j/n); q=q[0] if isinstance(q,tuple) else q; pts.append((q.x(),q.y()))
    ring(pts)
    for x,y,s,rot in HOLES:
        c_,s_=math.cos(math.radians(rot)),math.sin(math.radians(rot)); pts=[]
        for j in range(22):
            t=2*math.pi*j/22; u=1.06*s*math.copysign(abs(math.cos(t))**(2/2.35),math.cos(t)); v=0.94*s*math.copysign(abs(math.sin(t))**(2/2.35),math.sin(t)); pts.append((400*(x+u*c_-v*s_),400*(y+u*s_+v*c_)))
        ring(pts)
    return ' '.join(parts)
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
        m='cookies_icon_mono' if flat(name,t)=='round' else 'glaze_'+flat(name,t)+'_mono'
        logo_=name=='Sky'
        open(f'{an}/cookies_app_icon.xml' if logo_ else f'{an}/{f}_icon.xml','w').write(V+f'<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n    <background android:drawable="@drawable/{f}_bg" />\n    <foreground android:drawable="@drawable/{f}_fg" />\n    <monochrome android:drawable="@drawable/{m}" />\n</adaptive-icon>\n')
        if logo_:
            for q,px in(('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)):
                e=surface(S,S); c=e.getCanvas(); c.clear(0); c.save(); c.clipPath(squircle(24,24,S-48),True); c.translate(24,24); c.scale((S-48)/S,(S-48)/S); back(c,t); icon(c,t); c.restore(); pil(e).resize((px,px),Image.LANCZOS).save(f'{D}/drawable-{q}/cookies_app_icon.png',optimize=False)
            pil(d).convert('RGB').resize((512,512),Image.LANCZOS).save(os.path.join(OUT,'store.png'))
            e=surface(S,S); c=e.getCanvas(); c.clear(0); icon(c,t,S/2,S/2-20,440); pil(e).resize((512,512),Image.LANCZOS).save(os.path.join(OUT,'cookie.png'))
    for sh_,t in {flat(name,t):t for name,_,t in reversed(ICONS)}.items():
        n='cookies_icon_mono' if sh_=='round' else 'glaze_'+sh_+'_mono'
        open(f'{D}/drawable/{n}.xml','w').write(V+f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n    <!-- A cookie with a bite out of it and its chips cut out, for Android\'s themed icons. -->\n    <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{mono(t)}" />\n</vector>\n')
    # In the status bar and beside a notification: white on nothing. interface.py takes its shape for the screens and pages from here.
    open(f'{D}/drawable/cookies_notification.xml','w').write(V+f'<!-- Status bar and notification icon: the logo as a white shape, its chips as holes. Written by tools/icons/icons.py. -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android"\n    android:width="24dp"\n    android:height="24dp"\n    android:viewportWidth="24"\n    android:viewportHeight="24">\n    <path android:fillColor="#FFFFFFFF" android:fillType="evenOdd" android:pathData="{plain(24,11)}" />\n</vector>\n')
    print(total//1024,'KB'); sys.exit()
if __name__=='__main__':
    n=len(ICONS); cols=6; cell=300; sh=surface(cols*cell+60,((n+cols-1)//cols)*(cell+40)+40); c=sh.getCanvas(); c.clear(skia.ColorSetARGB(255,242,242,247)); f=skia.Font(skia.Typeface.MakeFromFile(os.path.join(os.path.dirname(__file__),'../../app/src/main/res/font/inter_medium.ttf')),23)
    for i,(name,shelf,t) in enumerate(ICONS):
        c.save(); c.translate(30+(i%cols)*cell+35,30+(i//cols)*(cell+40)); k=230/S; c.save(); c.scale(k,k); q=squircle(0,0,S)
        qs=skia.Path(q); qs.offset(0,20); c.drawPath(qs,P(Color4f=col('000000',0.16),MaskFilter=skia.MaskFilter.MakeBlur(skia.kNormal_BlurStyle,30)))
        c.save(); c.clipPath(q,True); back(c,t); icon(c,t); c.restore(); c.save(); c.clipPath(q,True); c.drawPath(q,P(Style=skia.Paint.kStroke_Style,StrokeWidth=10,Shader=lin((0,0),(S*0.7,S),[(0,W,0.85),(0.45,W,0.10),(1,W,0.35)]))); c.restore(); c.restore()
        w=f.measureText(name); c.drawString(name,115-w/2,268,f,P(Color4f=col('3C3C43'))); c.restore()
    save(sh,'set.png'); print(n)
