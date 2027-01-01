# Leaves out/ in a folder of its own on the results branch, for reading from elsewhere.
url="https://x-access-token:${GH_TOKEN}@github.com/${GITHUB_REPOSITORY}"; B=clear-check-results
find out -name '*.png' -exec mogrify -resize "$([[ "$1" == pictures* ]] && echo 1080x || echo 480x)" -format jpg -quality 88 {} \; -delete 2>/dev/null || true
gzip -f out/logcat.txt || true
for try in 1 2 3 4 5 6; do
  rm -rf /tmp/keep && mkdir /tmp/keep && cd /tmp/keep && git init -q -b x && git config user.name build && git config user.email build@localhost
  git fetch -q --depth 1 "$url" $B && git reset -q --hard FETCH_HEAD
  rm -rf "$1" && cp -r "$GITHUB_WORKSPACE/out" "$1" && git add -A && git commit -qm "Results $1 [skip ci]"
  git push -q "$url" HEAD:refs/heads/$B && exit 0
  sleep $((RANDOM % 9 + 2))
done
exit 1
