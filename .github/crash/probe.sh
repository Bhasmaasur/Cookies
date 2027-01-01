mkdir -p probe; cd probe
UA='Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.0.0 Mobile Safari/537.36'
get(){ curl -sSL -m 40 --compressed -A "$UA" -H 'Accept: text/html,*/*' -H 'Accept-Language: en-IN,en' "$1" -o "$2" -D "$2.h" -w "%{http_code} %{size_download} %{url_effective}\n"; grep -ioE '^speculation-rules.*' "$2.h"; grep -oiE '<script[^>]*speculationrules[^>]*>[^<]{0,1200}' "$2" | head -3; grep -c speculationrules "$2"; }
echo "== home"; get https://www.jagranjosh.com/ home.html
U=$(grep -oE 'https?://www\.jagranjosh\.com/[^"'"'"' ]*kamal[^"'"'"' ]*' home.html | sort -u | head -5); echo "$U"
echo "== section"; get https://www.jagranjosh.com/general-knowledge sec.html
U2=$(grep -ohE '(https?://www\.jagranjosh\.com)?/[a-z-]+/[^"'"'"' <>]*-[0-9]{8,}[^"'"'"' <>]*' home.html sec.html | sort -u | head -8); echo "$U2"
n=0; for u in $U $U2; do case $u in /*) u=https://www.jagranjosh.com$u;; esac; n=$((n+1)); [ $n -gt 4 ] && break; echo "== $u"; get "$u" a$n.html; done
for u in https://www.indiatv.in/ https://search.brave.com/ https://nvshq.org/ https://cmkamal.up.gov.in/ https://chrome.dev/prerender-demos/ ; do echo "== $u"; get $u x.html; done
