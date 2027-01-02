#!/bin/bash
# The whole test on every version, one client at a time to keep the size checks comparable.
cd "$(dirname "$0")/.." || exit 1
mkdir -p build
run() { for v in "$@"; do bash tools/test.sh "$v" > "build/out-$v.txt" 2>&1 && grep -q 'ALL CHECKS PASSED' "build/out-$v.txt" && echo "$v PASS" || echo "$v FAIL $(grep -a 'FAILED:' "build/out-$v.txt" | head -n 1)"; done; }
run 26.3 1.21.4 1.21.5 1.21.6 1.21.7 1.21.8 1.21.9 1.21.10 1.21.11 26.1 26.1.1 26.1.2 26.2 26.4 26.4.1 > build/result-all.txt
cat build/result-all.txt
[ "$(grep -c " PASS$" build/result-all.txt)" = 15 ]
