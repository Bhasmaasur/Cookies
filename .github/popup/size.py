import zipfile,sys,collections
def parts(f):
    d=collections.Counter()
    with zipfile.ZipFile(f) as z:
        for i in z.infolist(): d['/'.join(i.filename.split('/')[:2])]+=i.compress_size
    return d
d=parts(sys.argv[1])
for k,v in sorted(d.items(),key=lambda x:-x[1])[:12]: print(f'{v:>12} {k}')
print(sum(d.values()),'all')
