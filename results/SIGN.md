# Cookies 2.5.1: to sign

- `build/unsigned.apk.patch`: the unsigned app from the build of main, as the difference from the published `Cookies-2.5.0.apk`. Get it back with `zstd -d --long=27 --patch-from=Cookies-2.5.0.apk unsigned.apk.patch -o unsigned.apk`, then compare it with `build/unsigned.sha256`.
- Source: `git archive --format=zip --prefix="Cookies-2.5.1/"` of the commit in `build/revision.txt`, which is main. Compare it with `build/source.sha256`.
- Version 2.5.1, version code 115.
- `release-notes.md`: the text for the release page. Tag `v2.5.1`, target `main`, title `Cookies 2.5.1 for Android`.
- Files for the release: `Cookies-2.5.1.apk`, `Cookies-2.5.1-source.zip`, `SHA256SUMS.txt`.
