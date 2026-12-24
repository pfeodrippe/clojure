#!/bin/sh
# builds the instrumented copies into logs/work/trace/classes; the clone's sources are only read
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "$here/../../.." && pwd); b=$here/../logs/work/trace
J=""; [ -n "$JAVA_HOME" ] && J=$JAVA_HOME/bin/
rm -rf "$b/src" "$b/classes"; mkdir -p "$b/src" "$b/classes"
python3 "$here/instrument.py" "$root" "$b/src" && cp "$here/Trace.java" "$b/src/clojure/lang/" &&
"${J}javac" -nowarn -cp "${CLJ_CLASSES:-$root/target/classes}" -d "$b/classes" "$b"/src/clojure/lang/*.java 2>&1 | grep -v '^Note'
ls "$b/classes/clojure/lang" | wc -l
