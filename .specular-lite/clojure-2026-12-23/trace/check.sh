#!/bin/sh
# check.sh MODULE [cfg]: TLC on a trace module of ../models with the recorded data of ../logs/work/trace (one worker: the registers are per worker)
#   TLA2TOOLS  tla2tools.jar (default: the cache beside the clone)
here=$(cd "$(dirname "$0")" && pwd); b=$here/../logs/work/trace; root=$(cd "$here/../../../.." && pwd)
J=java; [ -n "$JAVA_HOME" ] && J=$JAVA_HOME/bin/java
cp "$here"/../models/*trace*.tla "$here"/../models/*trace*.cfg "$here/../models/stm.tla" "$here/../models/lazyseq.tla" "$b/" 2>/dev/null; cd "$b" || exit 1
perl -e 'alarm shift; exec @ARGV' "${SECS:-600}" "$J" -Xmx3g -Xss64m -XX:ActiveProcessorCount=4 -XX:+UseParallelGC -cp "${TLA2TOOLS:-$root/cache/tla2tools-1.8.0.jar}" tlc2.TLC -workers 1 -metadir "$b/states" -config "${2:-$1}.cfg" "$1.tla" 2>&1
rc=$?; rm -rf "$b/states" "$b"/*_TTrace*; exit $rc
