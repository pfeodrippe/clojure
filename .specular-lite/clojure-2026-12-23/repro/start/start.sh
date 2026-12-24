#!/bin/sh
# start.sh NEW_DIR [pairs...]: compiles Start.java and the app namespaces into NEW_DIR; then every pair "a b" of entry points, with several delays
here=$(cd "$(dirname "$0")" && pwd); root=$(cd "$here/../../../.." && pwd); o=$1; shift; J=${JAVA_HOME:+$JAVA_HOME/bin/}
[ -z "$CLJ_DEPS" ] && [ -f "$root/../classpath.txt" ] && CLJ_DEPS=$(cat "$root/../classpath.txt")
cp="${CLJ_CLASSES:-$root/target/classes}:$CLJ_DEPS"
if [ ! -d "$o" ]; then mkdir -p "$o"; "${J}javac" -cp "$cp" -d "$o" "$here/Start.java" || exit 1
  EXTRA_CP="$o:$here/src" "$here/../run.sh" 40 -e "(binding [*compile-path* \"$o\"] (compile 'app.core) (compile 'app.main) (compile 'app.other)) (doseq [[f v] {\"map.ser\" {1 2 \"a\" [1 2]} \"vec.ser\" [1 2 3] \"set.ser\" #{1.5 \"x\"} \"kw.ser\" :a/b \"rec.ser\" ((resolve 'app.core/->Point) 1 2)}] (with-open [s (java.io.ObjectOutputStream. (java.io.FileOutputStream. (str \"$o/\" f)))] (.writeObject s v)))" > /dev/null || exit 1; fi
for p in "$@"; do set -- $p; for d in ${DELAYS:-0 200 2000 20000}; do perl -e 'alarm 20; exec @ARGV' "${J}java" -Xmx512m -XX:ActiveProcessorCount=4 -Dser="$o" $JOPTS -cp "$o:$cp" Start "$1" "$2" "$d"; done; done
