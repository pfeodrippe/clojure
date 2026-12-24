#!/bin/sh
# jvms.sh: the races under other garbage collectors and compilers. JAVA2_HOME: a second JDK, e.g. one with Shenandoah (optional)
here=$(cd "$(dirname "$0")" && pwd); p1=$here
pick() {
  case $1 in
    range_race)  grep -v control | sed -n 's/.*truncated reading: \([0-9]*\) .*/\1/p' | tr '\n' ' ' ;;
    extend_race) sed -n 's/.*unusable: *//p' ;;
    multifn_hier) grep '^two threads\|and :guest' | sed 's/^.*: *{/{/' | tr '\n' ' ' ;;
    delay_poison) sed -n 's/.*any transaction: *\([0-9]*\)$/\1/p' ;;
    lazy_in_tx)  sed -n 's/.*open accounts: *\([0-9]*\) .*/\1/p' ;;
    pprint_dup)  sed -n 's/^pprint, pmap  *of 200 runs: *//p' ;;
    proxy_super) sed -n "s/.*code \([0-9]*\) times.*/\1/p" | tr '\n' ' ' ;;
    commute_retry_limit) grep -c 'commute .*RuntimeException' ;;
    *) tail -1 ;;
  esac; }
one() { # label, java home, options
  for f in "$p1/range_race.clj 4000" "$p1/extend_race.clj 5000" "$p1/multifn_hier.clj" "$p1/delay_poison.clj" "$p1/lazy_in_tx.clj" "$here/pprint_dup.clj" "$here/proxy_super.clj" "$here/commute_retry_limit.clj" "$here/lazy_shared.clj"; do
    n=$(basename "${f%% *}" .clj)
    printf '%-16s %-20s %s\n' "$1" "$n" "$(JAVA_HOME=$2 JOPTS=$3 "$here/run.sh" 120 $f 2>&1 | pick "$n" | cut -c1-200)"
  done; }
one "G1 (default)" "$JAVA_HOME" ""
one "ZGC" "$JAVA_HOME" "-XX:+UseZGC"
one "Parallel" "$JAVA_HOME" "-XX:+UseParallelGC"
one "C1 only" "$JAVA_HOME" "-XX:TieredStopAtLevel=1"
one "C2 only" "$JAVA_HOME" "-XX:-TieredCompilation"
[ -n "$JAVA2_HOME" ] && one "2nd, Shenandoah" "$JAVA2_HOME" "-XX:+UseShenandoahGC"
exit 0
