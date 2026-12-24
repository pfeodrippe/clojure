#!/bin/sh
# lazy.sh EPISODES SEED JITTER FAULT%: records and checks
here=$(cd "$(dirname "$0")" && pwd); b=$here/../logs/work/trace; rm -f "$b/LazyData.tla"
PRE_CP=$b/classes "$here/../repro/run.sh" 200 "$here/record_lazy.clj" "$b/LazyData.tla" "$1" "$2" "$3" 3 "$4" 2>&1 | tail -1
[ -n "$MUTATE" ] && python3 "$here/mutate.py" "$b/LazyData.tla" "$MUTATE"
sh "$here/check.sh" lazy_trace > "$b/out.txt"; grep -E "Error|violated|states generated|Finished in" "$b/out.txt" | grep -v "No error" | head -8; python3 "$here/rejected.py" "$b/LazyData.tla" "$b/out.txt"
