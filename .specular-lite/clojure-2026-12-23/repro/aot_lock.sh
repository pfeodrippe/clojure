#!/bin/sh
# aot_lock.sh DIR: the program from source, then compiled into DIR
here=$(cd "$(dirname "$0")" && pwd); d=${1:?a new directory for the classes}; mkdir -p "$d"; export JOPTS="-Daot.dir=$d"
EXTRA_CP=$here/src "$here/run.sh" 30 "$here/aot_lock.clj" run
EXTRA_CP=$here/src:$d "$here/run.sh" 30 "$here/aot_lock.clj" aot >/dev/null
EXTRA_CP=$d "$here/run.sh" 30 "$here/aot_lock.clj" run
