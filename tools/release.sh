#!/bin/bash
# Builds every jar and publishes the version in gradle.properties with its part of CHANGELOG.md.
# Refuses when something is not committed, not tested or missing. Uses the GitHub CLI login of BenjiSyS.
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f tools/local.env ] && . tools/local.env
export JAVA_HOME
unset GITHUB_TOKEN GH_TOKEN # a token of another account would win over the login
stop() { echo "$1" >&2; exit 1; }
version="$(sed -n 's/^mod.version=//p' gradle.properties | tr -d '\r')"
count="$(ls versions | wc -l)"
[ "$(gh api user --jq .login)" = BenjiSyS ] || stop "GitHub CLI is not logged in as BenjiSyS"
[ -z "$(git status --porcelain)" ] || stop "Commit first"
results=build/result-all.txt
[ -f "$results" ] && [ "$(wc -l < "$results")" -eq "$count" ] || stop "Run tools/test-all.sh first: incomplete results"
for dir in versions/*; do
    grep -Fxq "${dir##*/} PASS" "$results" || stop "Run tools/test-all.sh first: ${dir##*/} did not pass"
done
changed=$(find src versions/*/gradle.properties *.kts gradle.properties -newer "$results" -type f -print -quit)
[ -z "$changed" ] || stop "The source changed after the tests: $changed"
gh release view "v$version" > /dev/null 2>&1 && stop "v$version is already out"
title="$(sed -n "s/^## \($version - .*\)/\1/p" CHANGELOG.md | tr -d '\r')"
[ -n "$title" ] || stop "No '## $version - ...' in CHANGELOG.md"
awk -v v="## $version - " 'index($0, v) == 1 { on = 1; next } /^## / { on = 0 } on' CHANGELOG.md > build/notes.md
printf '\n**Which file?** Take the one that ends with your Minecraft version, or use the [download page](https://benjisys.github.io). You also need [Fabric API](https://modrinth.com/mod/fabric-api).\n' >> build/notes.md
rm -f jars/*.jar
./gradlew collect --console=plain -q
[ "$(ls jars/factory-blueprints-"$version"+*.jar | wc -l)" = "$count" ] || stop "Not $count jars in jars/"
git push origin HEAD:main
gh release create "v$version" jars/*.jar --target "$(git rev-parse HEAD)" --title "$title" --notes-file build/notes.md --latest
gh workflow run site.yml -R BenjiSyS/benjisys.github.io --ref main # puts the new version on the download page
