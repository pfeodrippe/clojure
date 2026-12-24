#!/bin/sh
# aot_names.sh NEW_DIR: four namespaces that work from source; the same after AOT compilation
here=$(cd "$(dirname "$0")" && pwd); out=$1; [ -n "$out" ] && [ ! -e "$out" ] || { echo "give a new directory"; exit 2; }; mkdir -p "$out"
export EXTRA_CP="$out:$here/src"
echo '(doseq [n (quote [names.dash names.upper names.twice names.wrap])] (println n (try (require n) ((resolve (symbol (str n) "run"))) (catch Throwable t (str (or (ex-cause t) t))))))' > "$out/run.clj"
echo "(binding [*compile-path* \"$out\"] (doseq [n '[names.dash names.upper names.twice names.wrap]] (compile n)))" > "$out/compile.clj"
echo "from source:"; "$here/run.sh" 30 "$out/run.clj"; "$here/run.sh" 30 "$out/compile.clj"; echo "after AOT:"; "$here/run.sh" 30 "$out/run.clj"
