# Pictures for the test page: people in patterned clothes, one of them on two walls and in three sizes.
import random, sys
from PIL import Image, ImageDraw
def person(seed, wall, w=1000, h=1500):
    r=random.Random(seed); im=Image.new('RGB',(w,h),wall); d=ImageDraw.Draw(im); k=w/400
    d.ellipse([130*k,50*k,270*k,190*k],fill=(196,150,120)); d.rectangle([90*k,180*k,310*k,h],fill=(r.randrange(90,200),30,r.randrange(20,160)))
    for _ in range(170):
        x=(100+r.randrange(200))*k; y=(190+r.randrange(400))*k; c=tuple(r.randrange(256) for _ in 'rgb'); a=(5+r.randrange(16))*k
        (d.ellipse if r.random()<.5 else d.rectangle)([x-a,y-a*.7,x+a,y+a*.7],fill=c)
    return im
out=sys.argv[1]
walls=[(190,180,184),(40,60,110),(230,200,150),(30,30,34),(120,150,120)]
person(1,(96,104,48)).resize((500,750)).save(f'{out}/lady-green.jpg',quality=88)
person(1,(190,180,184)).save(f'{out}/lady-grey-large.jpg',quality=90)
person(1,(190,180,184)).crop((60,150,960,1350)).resize((420,560)).save(f'{out}/lady-crop.png')
for i in range(2,16): person(i,walls[i%5]).resize((500,750) if i%4 else (1200,1800)).save(f'{out}/person-{i}.jpg',quality=85)
