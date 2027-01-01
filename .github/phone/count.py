import glob,xml.etree.ElementTree as E
n=f=s=0
for p in glob.glob('app/build/test-results/testDebugUnitTest/*.xml'):
    r=E.parse(p).getroot(); n+=int(r.get('tests')); s+=int(r.get('skipped')); f+=int(r.get('failures'))+int(r.get('errors'))
    for c in r.iter('testcase'):
        for x in c.findall('failure')+c.findall('error'): print('FAILED',c.get('classname'),c.get('name'),(x.get('message') or '')[:400])
print('tests',n,'failed',f,'skipped',s)
