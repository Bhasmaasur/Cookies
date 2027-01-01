url="https://x-access-token:${GH_TOKEN}@github.com/${GITHUB_REPOSITORY}"; B=tab-drag-results
gzip -f out/logcat.txt || true
for try in 1 2 3 4 5 6 7 8; do
  rm -rf /tmp/keep && mkdir /tmp/keep && cd /tmp/keep && git init -q -b x && git config user.name build && git config user.email build@localhost
  git fetch -q --depth 1 "$url" $B && git reset -q --hard FETCH_HEAD
  rm -rf "$1" && cp -r "$GITHUB_WORKSPACE/out" "$1" && git add -A && git commit -qm "Results $1 ${GITHUB_SHA::7} [skip ci]"
  git push -q "$url" HEAD:refs/heads/$B && exit 0
  sleep $((RANDOM % 9 + 2))
done
exit 1
