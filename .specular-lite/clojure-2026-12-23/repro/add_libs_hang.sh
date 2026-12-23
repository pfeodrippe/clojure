#!/bin/sh
# usage: add_libs_hang.sh N   (N = number of dependencies to download from a local file:// repository)
D=$(cd "$(dirname "$0")" && pwd); W=$D/addlibs; N=$1
rm -rf "$W/repo-$N" "$W/m2-$N"; mkdir -p "$W/cfg" "$W/cache" "$W/work"; echo '{}' > "$W/cfg/deps.edn"
python3 "$W/make_repo.py" "$W/repo-$N" "$N"
cd "$W/work"; export CLJ_CONFIG="$W/cfg" CLJ_CACHE="$W/cache" GITLIBS="$W/gitlibs" JAVA_HOME=/Users/pfeodrippe/.sdkman/candidates/java/23-open
JOPTS="-Djstack=$JAVA_HOME/bin/jstack" "$D/run.sh" 170 "$D/add_libs_hang.clj" "$W/repo-$N" "$W/m2-$N" "$N"
rm -rf "$W/repo-$N" "$W/m2-$N"
