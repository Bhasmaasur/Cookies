#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d ./updater-test.XXXXXXXX)"
trap 'rm -rf "$out"' EXIT
java com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$out" \
  app/src/main/java/app/cookies/browser/updates/UpdatePolicy.java \
  app/src/main/java/app/cookies/browser/updates/EnginePolicy.java \
  app/src/main/java/app/cookies/browser/browser/CleanLinks.java \
  app/src/test/java/app/cookies/browser/browser/CleanLinkChecks.java \
  app/src/test/java/app/cookies/browser/updates/UpdatePolicyChecks.java \
  app/src/test/java/app/cookies/browser/updates/EnginePolicyChecks.java
java -cp "$out" app.cookies.browser.updates.UpdatePolicyChecks
java -cp "$out:app/src/test/resources" app.cookies.browser.updates.EnginePolicyChecks
java -cp "$out" app.cookies.browser.browser.CleanLinkChecks
