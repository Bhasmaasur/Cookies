# Leaves out/ on a branch of its own, for reading from elsewhere.
set -e
url="https://x-access-token:${GH_TOKEN}@github.com/${GITHUB_REPOSITORY}"
rm -rf /tmp/keep && mkdir /tmp/keep && cp -r out /tmp/keep/out && cd /tmp/keep
find out -name '*.png' -exec mogrify -resize 360x -format jpg -quality 75 {} \; -delete 2>/dev/null || true
gzip -f out/logcat.txt || true
git init -q -b x && git config user.name build && git config user.email build@localhost && git add -A && git commit -qm "Results $1 [skip ci]"
git push -qf "$url" "HEAD:refs/heads/crash-results-$1"
