#!/bin/sh
# Runs every reproduction on the unmodified build (or on $CLJ_CLASSES) and keeps the output in logs/final/$1-NAME.txt
D=$(cd "$(dirname "$0")/.." && pwd); L=$D/logs/final; mkdir -p "$L"; V=${1:-master}
export EXTRA_CP=$D/repro/reqlock/src
r(){ n=$1; t=$2; shift; shift; "$D/repro/run.sh" "$t" "$D/repro/$n.clj" "$@" > "$L/$V-$n.txt" 2>&1; echo "$V $n exit=$?"; }
r stm_deadlock 150 5
r lost_sends 100
r lost_sends_det 60
r delay_poison 100
r lazy_in_tx 100
r swallow 100
r commute_skew 60
r history_deadlock 60
r validator_race 100
r range_race 150
r range_pmap 100
r protocol_fn_meta 30
r extend_race 100
r multifn_hier 90
r seque_nested 60
r seque_action 60
r agent_reject 60
r caller_runs 60
r agent_watch_throws 30
r client_code_locks 90
r reload_all 60
r server_restart 100
r exec_stdin 30
r prepl_print 60
r probe2 60
r merge_pair 40
