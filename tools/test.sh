#!/bin/bash
# Plays the test in a real client on a hidden desktop (Windows only): tools/test.sh 26.3
# Only one part: BLUEPRINT_PART=click, floors, online, packs, settings, wiki or size (129 by 129 plot and ten-floor tower).
# Needs FACTORYMC_FILES (see README). Your own JAVA_HOME, PYTHON and FACTORYMC_FILES can go in tools/local.env, which git ignores.
cd "$(dirname "$0")/.." || exit 1
fixtures=${FACTORYMC_FILES:-}
[ -f tools/local.env ] && . tools/local.env
[ -z "$fixtures" ] || FACTORYMC_FILES=$fixtures
here="$(pwd -W)"; here="${here//\//\\}"
mkdir -p "build/tmp-$1"; export TMP="$here\\build\\tmp-$1" TEMP="$here\\build\\tmp-$1" JAVA_HOME FACTORYMC_FILES
env -u PYTHONHOME -u PYTHONPATH "${PYTHON:-python}" -I tools/hidden.py "build/test-$1.log" 600 "cmd /c $here\\gradlew.bat --no-daemon --console=plain :$1:runClientGameTest"
status=$?
echo "$1 exit $status"; grep -aE "FAILED|AssertionError|error:|ALL CHECKS PASSED|BLUEPRINT .* works?$" "build/test-$1.log" | cut -c1-300 | tail -n 20
exit "$status"
