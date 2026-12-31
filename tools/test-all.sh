#!/bin/bash
# The whole test on every version, two at a time. 1.21.11 runs alone at the end: beside another client it can crash while starting.
cd "$(dirname "$0")/.." || exit 1
rm -f build/result-*.txt
run() { for v in "$@"; do bash tools/test.sh "$v" > "build/out-$v.txt" 2>&1; grep -q 'ALL CHECKS PASSED' "build/out-$v.txt" && echo "$v PASS" || echo "$v FAIL $(grep -a 'FAILED:' "build/out-$v.txt" | head -n 1)"; done; }
run 26.3 1.21.4 1.21.6 1.21.8 1.21.10 26.1.1 26.2 26.4.1 > build/result-a.txt &
run 1.21.5 26.4 1.21.7 1.21.9 26.1 26.1.2 > build/result-b.txt &
wait; run 1.21.11 > build/result-c.txt; cat build/result-*.txt; ! grep -q FAIL build/result-*.txt
