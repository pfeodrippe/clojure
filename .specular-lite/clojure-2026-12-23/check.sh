#!/bin/sh
# check.sh MODULE [workers] [seconds] [heap] [extra TLC args]  -> logs/MODULE.log
export SPECULAR_LITE_CACHE=/Users/pfeodrippe/dev/specular-clojure/cache SPECULAR_LITE_JAVA=/Users/pfeodrippe/.sdkman/candidates/java/23-open/bin/java
D=/Users/pfeodrippe/dev/specular-clojure/clojure/.specular-lite/clojure-2026-12-23; cd $D/models
m=$1; w=${2:-3}; s=${3:-600}; h=${4:-3g}; shift; shift; shift; shift
rm -f $D/logs/$m.log* $D/logs/$m.trace.json $D/logs/$m.run.json
perl -e 'alarm shift; exec @ARGV' $s python3 /Users/pfeodrippe/dev/specular-clojure/skill/scripts/tlc.py check $m.tla --config $m.cfg --log $D/logs/$m.log --workers $w --heap $h -- -metadir $D/states/$m "$@" > $D/logs/$m.out 2>&1
rc=$?; rm -rf $D/states/$m; rm -f $D/models/${m}_TTrace*
echo "$m rc=$rc | $(grep -E '^Error: Inv|^Error: (Dead|when|Eval)|No error has|is violated' $D/logs/$m.log | sort -u | head -3 | tr '\n' '|') $(grep -E '^[0-9,]+ states generated' $D/logs/$m.log | tail -1) $(grep 'depth of the complete' $D/logs/$m.log)"
