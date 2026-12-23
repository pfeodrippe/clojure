#!/bin/sh
# usage: run.sh SECONDS file.clj [args...]   (runs an unmodified Clojure build with a time limit)
C=/Users/pfeodrippe/dev/specular-clojure/clojure
T=$1; shift
exec perl -e 'alarm shift; exec @ARGV' "$T" /Users/pfeodrippe/.sdkman/candidates/java/23-open/bin/java $JOPTS -Xmx1g -XX:ActiveProcessorCount=4 -cp "${CLJ_CLASSES:-$C/target/classes}:$(cat $C/../classpath.txt)${EXTRA_CP:+:$EXTRA_CP}" clojure.main "$@"
