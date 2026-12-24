#!/bin/sh
# check.sh MODULE...: checks configurations of models/ with TLC, one after the other; full output in logs/MODULE.log, one line each on stdout
#   SECS time limit (600), WORKERS (3), TLA2TOOLS tla2tools.jar (default: the cache beside the clone), java from JAVA_HOME or PATH
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "$here/../../.." && pwd); w=$here/logs/work/mc; mkdir -p "$w"; cp "$here"/models/*.tla "$here"/models/*.cfg "$w/"
J=java; [ -n "$JAVA_HOME" ] && J=$JAVA_HOME/bin/java
cd "$w" || exit 1
for m in "$@"; do l=$here/logs/$m.log
  perl -e 'alarm shift; exec @ARGV' "${SECS:-600}" "$J" -Xmx3500m -XX:ActiveProcessorCount=4 -XX:+UseParallelGC -cp "${TLA2TOOLS:-$root/cache/tla2tools-1.8.0.jar}" tlc2.TLC -workers "${WORKERS:-3}" -metadir "$w/states" -config "$m.cfg" "$m.tla" > "$l" 2>&1
  echo "$m rc=$? | $(grep -E '^Error: Inv|No error has|is violated' "$l" | sort -u | head -2 | tr '\n' '|') $(grep 'states generated' "$l" | tail -1) $(grep 'depth of the complete' "$l")"
  rm -rf states ./*_TTrace*; done
