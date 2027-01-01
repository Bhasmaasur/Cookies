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

# A site that loads its links early, and a while later asks to turn off the ad blocker: from then on Cookies gives its pages another script.
page('wall','Wall',R%'immediate','<div id=w style="display:none;position:fixed;inset:0;z-index:9999;background:#000c"><div style="background:#fff;margin:120px 20px;padding:20px"><h2>Ad blocker detected</h2><p>Please disable your ad blocker to continue reading this site.</p><button onclick="location.reload()">I have disabled my ad blocker</button></div></div><script>if(!document.prerendering)setTimeout(()=>{w.style.display="block"},9000)</script>')

page('wall2','Wall two',R%'moderate')

# Opened ahead, well before the tap. "late": the site asks to turn off the ad blocker after its links were opened ahead.
def bare(name,body): open(f'site/{name}.html','w').write(f'<!doctype html><meta name=viewport content="width=device-width,initial-scale=1"><title>{name}</title>{body}')
def opener(name,to,extra=''): bare(name,f"""<script type="speculationrules">{{"prerender":[{{"source":"list","urls":["{to}.html"],"eagerness":"immediate"}}]}}</script><h1>{name}</h1><p style="height:180px">Words.</p><p><a href="{to}.html">Link to the page opened ahead</a></p><p>{'More words about nothing much. '*40}</p>{extra}""")
ASK='<h2>Ad blocker detected</h2><p>Please disable your ad blocker to continue reading this site.</p>'
bare('askpage',ASK); bare('plain','<h1>Plain</h1><p>'+'Words. '*300)
BOX="""<script>let k=0;const t=setInterval(()=>{if(++k>6)return clearInterval(t);const d=document.createElement('div');d.style.cssText='position:fixed;inset:0;z-index:9999;background:#fffd';d.innerHTML=`%s`;document.body.append(d)},900)</script>"""%ASK
bare('askover','<h1>Again</h1><p>'+'Words. '*300+'</p>'+BOX)
opener('late','plain',"""<script>setTimeout(()=>{const d=document.createElement('div');d.style.cssText='position:fixed;inset:0;z-index:9999;background:#fffd';d.innerHTML=`%s`;document.body.append(d)},6000)</script>"""%ASK)
opener('aheadpage','askpage'); opener('aheadover','askover'); opener('aheadplain','plain')
