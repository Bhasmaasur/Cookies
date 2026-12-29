#!/usr/bin/env python3
"""Makes app/src/main/baselineProfiles: the code a phone should have ready compiled when Cookies is installed.

Build the release without shrinking (isMinifyEnabled = false), so names stay as they are in the source, start it a
few times on a phone with root, and write down what ran:

    adb shell kill -s SIGUSR1 $(adb shell pidof io.github.bhasmaasur.cookies.browser)
    adb shell cmd package dump-profiles --dump-classes-and-methods io.github.bhasmaasur.cookies.browser

That file, from /data/misc/profman, is start.txt. Go through the screens, do the same again: round.txt. Then:

    python3 tools/profile/make.py start.txt round.txt
"""
import re, sys, pathlib

OUT = pathlib.Path(__file__).resolve().parents[2] / "app/src/main/baselineProfiles"
KEEP = re.compile(r"L(app/cookies|com/kyant|androidx|kotlin|kotlinx|okhttp3|okio)/")
# Made by the build itself, with other names each time.
MADE = re.compile(r"\$\$ExternalSynthetic|\$r8\$|_Impl\b|/R\$")
# All of Cookies' own code and its glass: also the screens nobody opened while the lists were made.
OWN = ["HPLapp/cookies/browser/**->**(**)**", "HPLcom/kyant/**->**(**)**"]


def read(path):
    methods, classes = set(), set()
    for line in open(path, encoding="utf-8"):
        rule = line.strip().lstrip("HSP")
        if not KEEP.match(rule) or MADE.search(rule):
            continue
        (methods if "->" in rule else classes).add(rule)
    return methods, classes


def whole(rules, flags):
    """Every method of the classes these are in: one line for each class, and the file stays small."""
    return sorted({flags + r[1:].split(";->")[0] + ";->**(**)**" for r in rules})


start, start_classes = read(sys.argv[1])
rest, _ = read(sys.argv[2])
known = {r.split(";->")[0] for r in start}
rest = {r for r in rest if r.split(";->")[0] not in known and not r.startswith(("Lapp/cookies/", "Lcom/kyant/"))}
OUT.mkdir(parents=True, exist_ok=True)
ready = whole(start, "HSPL") + whole(rest, "HPL") + sorted(start_classes)
(OUT / "cookies.txt").write_text("\n".join(OWN + ready) + "\n", encoding="utf-8")
# Which code stands first in the app, method by method: this one is read as it is.
(OUT / "startup-prof.txt").write_text("\n".join(sorted("HSPL" + r[1:] for r in start) + sorted(start_classes)) + "\n", encoding="utf-8")
print(len(start), "methods and", len(start_classes), "classes at the start,", len(whole(rest, "")), "more classes later")
