# A page like the ones Grabber had trouble with: a stream in three qualities with its sound apart, plus files.
set -e
mkdir -p site/hls && cd site
(cd /tmp && npm pack hls.js@1.5.20 >/dev/null 2>&1 && tar xzf hls.js-*.tgz) && cp /tmp/package/dist/hls.min.js .
ffmpeg -v error -f lavfi -i testsrc2=s=1920x1080:r=30:d=12 -f lavfi -i sine=440:d=12 -filter_complex "[0:v]split=3[a][b][c];[b]scale=1280:720[b1];[c]scale=640:360[c1]" \
  -map "[a]" -map "[b1]" -map "[c1]" -map 1:a -c:v libx264 -pix_fmt yuv420p -preset veryfast -g 60 -b:v:0 3M -b:v:1 1500k -b:v:2 500k -c:a aac -b:a 128k \
  -f hls -hls_time 3 -hls_playlist_type vod -hls_segment_type fmp4 -hls_segment_filename 'hls/seg_%v_%03d.m4s' -hls_fmp4_init_filename 'init_%v.mp4' -master_pl_name master.m3u8 \
  -var_stream_map "v:0,agroup:aud v:1,agroup:aud v:2,agroup:aud a:0,agroup:aud,default:yes" hls/out_%v.m3u8
mkdir -p ts; ffmpeg -v error -f lavfi -i testsrc=s=1280x720:r=30:d=12 -f lavfi -i sine=300:d=12 -filter_complex "[0:v]split=2[a][b];[b]scale=640:360[b1]" -map "[a]" -map 1:a -map "[b1]" -map 1:a \
  -c:v libx264 -pix_fmt yuv420p -preset veryfast -g 60 -b:v:0 1500k -b:v:1 500k -c:a aac -f hls -hls_time 3 -hls_playlist_type vod -hls_segment_filename 'ts/part_%v_%03d.ts' -master_pl_name index.m3u8 -var_stream_map "v:0,a:0 v:1,a:1" ts/level_%v.m3u8
cat hls/master.m3u8 ts/index.m3u8
for s in 1920x1080:1080 1280x720:720; do ffmpeg -v error -f lavfi -i smptebars=s=${s%:*}:r=30:d=6 -f lavfi -i sine=600:d=6 -c:v libx264 -pix_fmt yuv420p -preset veryfast -c:a aac -shortest -movflags +faststart second-clip-${s#*:}p.mp4; done
for s in 1600 800 400; do ffmpeg -v error -f lavfi -i mandelbrot=s=${s}x$((s*3/4)) -frames:v 1 garden-$s.jpg; done
printf '%%PDF-1.4\n%0.s' 1 > "annual-report.pdf"; head -c 90000 /dev/urandom >> annual-report.pdf; head -c 60000 /dev/urandom > annual-report.docx
pip install -q --break-system-packages pillow; mkdir -p people; python3 ../.github/build-check/people.py people
(echo '<!doctype html><meta name=viewport content="width=device-width"><title>Sarees</title><h1>Sarees</h1>'; for f in people/*; do echo "<img src=$f width=90>"; done) > people.html
cat > live.html <<'H'
<!doctype html><meta name=viewport content="width=device-width"><title>River walk</title><h1>River walk</h1><p id=s>Loading
<script>(async()=>{const get=u=>fetch(u).then(r=>r.arrayBuffer());await get('ts/index.m3u8');for(const q of [0,1]){await get('ts/level_'+q+'.m3u8');for(let i=0;i<4;i++)await get('ts/part_'+q+'_00'+i+'.ts')}document.getElementById('s').textContent='Loaded'})()</script>
H
cat > page.html <<'H'
<!doctype html><meta name=viewport content="width=device-width"><title>Holiday film</title>
<h1>Holiday film</h1><p id=s>Loading
<p><video src="second-clip-1080p.mp4" controls width=200 title="Second clip" preload=none></video>
<p><a href="second-clip-1080p.mp4">Second clip 1080p</a> <a href="second-clip-720p.mp4">Second clip 720p</a>
<p><a href="annual-report.pdf">Annual report</a> <a href="annual-report.docx">Annual report</a>
<p><img src="garden-800.jpg" srcset="garden-400.jpg 400w, garden-800.jpg 800w, garden-1600.jpg 1600w" width=300 alt="Garden">
<script>
// What a player asks for, without playing: the emulator's own decoder crashes on it.
(async()=>{const get=u=>fetch(u).then(r=>r.arrayBuffer());await get('hls/master.m3u8');
for(const q of [2,1,0,3]){await get('hls/out_'+q+'.m3u8');await get('hls/init_'+q+'.mp4');for(let i=0;i<4;i++)await get('hls/seg_'+q+'_00'+i+'.m4s')}
document.getElementById('s').textContent='Loaded'})()
</script>
H
cp ../app/src/main/res/drawable-nodpi/glaze_golden_fg.webp cookie.webp
cat > article.html <<'H'
<!doctype html><meta name=viewport content="width=device-width,initial-scale=1"><title>The perfect cookie</title>
<style>body{margin:0;font:17px/1.6 Roboto,sans-serif;color:#222;background:#fff}header{background:linear-gradient(135deg,#ff9a5a,#f2556b 55%,#7b4dff);color:#fff;padding:34px 22px 26px}
h1{margin:0;font-size:34px;line-height:1.1}main{padding:6px 22px 60px}.p{height:230px;border-radius:18px;margin:20px 0;background:linear-gradient(120deg,#0fb8ad,#1fc8db 50%,#2cb5e8)}.q{background:linear-gradient(120deg,#f7b733,#fc4a1a)}.r{background:linear-gradient(120deg,#11998e,#38ef7d)}
nav{display:flex;gap:18px;padding:14px 22px;border-bottom:1px solid #eee;font-weight:600}img{display:block;margin:auto;height:230px}</style>
<nav><span>Bakery</span><span>Recipes</span><span>About</span></nav>
<header><p style="margin:0 0 8px;opacity:.85">Kitchen notes</p><h1>The perfect cookie, one tray at a time</h1><img src=cookie.webp></header>
<main><p>Brown the butter slowly, until it smells of nuts. Let it cool before the sugar goes in, or the dough will be greasy and the cookies flat.
<div class=p></div><h2>Rest the dough</h2><p>A night in the fridge does more than any trick: the flour drinks up the butter, the sugar deepens, and the edges stay crisp while the middle stays soft.
<div class="p q"></div><h2>Salt at the end</h2><p>A few flakes on top as they come out of the oven. <a href="page.html">Watch the film</a> to see how much is enough.
<div class="p r"></div><p>Eat one warm. Hide the rest.<p>Then bake again tomorrow, with a little more chocolate than you think is sensible.<div class=p></div><div class="p q"></div></main>
H
(cat article.html | sed 's/color:#222;background:#fff/color:#ddd;background:#101114/;s/#eee/#26272b/;s/The perfect cookie<\/title>/After dark<\/title>/') > dark.html
