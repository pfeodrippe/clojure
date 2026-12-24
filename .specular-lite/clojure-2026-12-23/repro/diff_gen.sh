#!/bin/sh
# diff_gen.sh SEED N OUT_DIR: evaluates the same random programs with this clone's classes and with 1.12.6 and shows the lines that differ
here=$(cd "$(dirname "$0")" && pwd); o=$3; mkdir -p "$o"; old=${OLD_JAR:-$HOME/.m2/repository/org/clojure/clojure/1.12.6/clojure-1.12.6.jar}
JOPTS="-Dforms=true $JOPTS" "$here/run.sh" 110 "$here/diff_gen.clj" "$1" "$2" > "$o/new.txt" 2> "$o/new.err"
CLJ_CLASSES=$old JOPTS="-Dforms=true $JOPTS" "$here/run.sh" 110 "$here/diff_gen.clj" "$1" "$2" > "$o/old.txt" 2> "$o/old.err"
sed 's/ <= .*//' "$o/new.txt" > "$o/new.cut"; sed 's/ <= .*//' "$o/old.txt" > "$o/old.cut"
# known: hinted protocol methods failed on 1.12.6 (CLJ-1548), so those lines are left out
echo "programs: $(wc -l < "$o/new.txt") and $(wc -l < "$o/old.txt"), different: $(diff "$o/new.cut" "$o/old.cut" | grep '^>' | grep -vc 'IFn$OLO')"
