#!/bin/sh
# stm.sh EPISODES SEED JITTER [MODULE]: records and checks
here=$(cd "$(dirname "$0")" && pwd); b=$here/../logs/work/trace; m=${4:-stm_trace}
rm -f "$b/StmData.tla"; PRE_CP=$b/classes "$here/../repro/run.sh" 200 "$here/record_stm.clj" "$b/StmData.tla" StmData "$1" "$2" "$3" 3 2 2>&1 | tail -1
[ -n "$MUTATE" ] && python3 "$here/mutate.py" "$b/StmData.tla" "$MUTATE"
sh "$here/check.sh" "$m" > "$b/out.txt"; grep -E "Error|violated|states generated|Finished" "$b/out.txt" | grep -v "No error" | head -8; python3 "$here/rejected.py" "$b/StmData.tla" "$b/out.txt"

E=$(tr -d '\n' < "$b/out.txt" | grep -o '"rejected", *[0-9]*' | head -1 | tr -dc 0-9); [ -n "$E" ] && [ -z "$MUTATE" ] && python3 "$here/show.py" "$b/StmData.tla" "$E" 0 200
