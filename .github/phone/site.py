import os
os.makedirs('site',exist_ok=True)
def bare(name,body): open(f'site/{name}.html','w').write(f'<!doctype html><meta name=viewport content="width=device-width,initial-scale=1"><title>{name}</title>{body}')
bare('plain','<h1>Plain</h1><p>'+'Words. '*200)
