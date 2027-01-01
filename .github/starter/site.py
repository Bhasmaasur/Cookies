import os
os.makedirs('site',exist_ok=True)
def bare(name,body): open(f'site/{name}.html','w').write(f'<!doctype html><meta name=viewport content="width=device-width,initial-scale=1"><title>{name}</title>{body}')
bare('plain','<h1>Plain</h1><p>'+'Words. '*200)

import random; random.seed(1)
W='card item post title menu row share box list news banner side main head foot link photo text wrap ad'.split()
bare('big','<h1>Big</h1>'+''.join(f'<div id="{random.choice(W)}-{i}" class="{random.choice(W)} {random.choice(W)}-{i%900} {random.choice(W)}_{random.choice(W)}"><a href="#{i}">Link {i}</a><span class="{random.choice(W)}-{random.choice(W)}">Words</span></div>' for i in range(4000)))
