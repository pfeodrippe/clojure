#!/bin/sh
# usage: run.sh SECONDS file.clj [args...]
# Runs a program on the unmodified Clojure build of this clone, with a time limit.
#   CLJ_CLASSES  classes directory or jar to test   (default: target/classes of the clone; use a release jar for 1.12.6)
#   CLJ_DEPS     the other jars (spec.alpha etc.)   (default: classpath.txt beside the clone, if it exists)
#   EXTRA_CP     put behind the classpath           PRE_CP  put before it
#   JAVA_HOME    or java from PATH;  JOPTS  more JVM options (default heap 1g, 4 processors)
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "$here/../../.." && pwd)
J=java; [ -n "$JAVA_HOME" ] && J=$JAVA_HOME/bin/java
[ -z "$CLJ_DEPS" ] && [ -f "$root/../classpath.txt" ] && CLJ_DEPS=$(cat "$root/../classpath.txt")
T=$1; shift
exec perl -e 'alarm shift; exec @ARGV' "$T" "$J" -Xmx1g -XX:ActiveProcessorCount=4 -Dclojure.main.report=stderr $JOPTS \
  -cp "${PRE_CP:+$PRE_CP:}${CLJ_CLASSES:-$root/target/classes}:$CLJ_DEPS${EXTRA_CP:+:$EXTRA_CP}" clojure.main "$@"
