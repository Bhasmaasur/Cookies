# Leaves out/ in results/<job> on this branch; the jobs finish in any order, so it tries again after another's push.
set -e
url="https://x-access-token:${GH_TOKEN}@github.com/${GITHUB_REPOSITORY}"
git config user.name build; git config user.email build@localhost
git rev-parse HEAD > out/revision.txt
for i in 1 2 3 4 5 6; do
  git fetch -q --depth 50 "$url" work
  if ! git merge-base --is-ancestor "$GITHUB_SHA" FETCH_HEAD 2>/dev/null && [ "$(git rev-parse FETCH_HEAD)" != "$GITHUB_SHA" ]; then echo "superseded"; exit 0; fi
  rm -rf /tmp/w && git worktree prune && git worktree add -q --force /tmp/w FETCH_HEAD
  rm -rf "/tmp/w/results/$1" && mkdir -p /tmp/w/results && cp -r out "/tmp/w/results/$1"
  git -C /tmp/w add -A -f && git -C /tmp/w commit -q -m "Results: $1 [skip ci]"
  if git -C /tmp/w push -q "$url" HEAD:work; then exit 0; fi
  sleep $((i * 3))
done
exit 1
