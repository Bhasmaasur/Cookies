import os
os.makedirs('site',exist_ok=True)
def page(name,title,rules,extra=''):
    links=''.join(f'<p>Some words before it. <a href="{n}.html">Link to {n}</a></p><p>'+('More words about nothing much. '*25)+'</p>' for n in ('one','two','three','four'))
    open(f'site/{name}.html','w').write(f'''<!doctype html><meta name=viewport content="width=device-width,initial-scale=1"><title>{title}</title>
{f'<script type="speculationrules">{rules}</script>' if rules else ''}
<h1>{title}</h1>{links}{extra}<script>document.title+=document.prerendering?' (ahead)':''</script>''')
R='{"prerender":[{"where":{"href_matches":"/*"},"eagerness":"%s"}]}'
for n in ('one','two','three','four'): page(n,'Page '+n,R%'moderate')
page('conservative','Conservative',R%'conservative'); page('moderate','Moderate',R%'moderate'); page('eager','Eager',R%'eager'); page('immediate','Immediate',R%'immediate'); page('none','None','')
page('frames','Frames',R%'moderate','<iframe src="http://127.0.0.1:9/x.html"></iframe><iframe src="two.html"></iframe>')
