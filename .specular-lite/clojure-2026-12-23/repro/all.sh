#!/bin/sh
# all.sh LABEL [NAME...]: runs every reproduction (or only those named) on the unmodified build, or on $CLJ_CLASSES; output in logs/final/LABEL-NAME.txt
#   EXTRA_LIB  the core.rrb-vector jar for into_meta (optional)
D=$(cd "$(dirname "$0")/.." && pwd); L=$D/logs/final; mkdir -p "$L" "$D/logs/work"; V=${1:-master}; shift; ONLY=" $* "
want(){ [ "$ONLY" = "  " ] && return 0; case "$ONLY" in *" $1 "*) return 0;; esac; return 1; }
r(){ n=$1; t=$2; shift; shift; want "$n" || return 0; EXTRA_CP=$D/repro/reqlock/src${EXTRA_LIB:+:$EXTRA_LIB} "$D/repro/run.sh" "$t" "$D/repro/$n.clj" "$@" > "$L/$V-$n.txt" 2>&1; echo "$V $n exit=$?"; }
s(){ n=$1; f=$2; shift; shift; want "$n" || return 0; rm -rf "$D/logs/work/$n"; "$D/repro/$f" "$D/logs/work/$n" "$@" > "$L/$V-$n.txt" 2>&1; echo "$V $n exit=$?"; rm -rf "$D/logs/work/$n"; }
# bugs 1 to 22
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
# bugs 23 to 47
for n in bigdec macro_hint or_symbol copy_path into_meta edn_tag selector_arg case_forms min_value param_tags_bridge vthreads_var; do r $n 30; done
r prepl_print_lock 60
r var_meta_lock 60
r commute_retry_limit 60
r ensure_livelock 110
r pprint_dup 60
s aot_lock aot_lock.sh
r proxy_super 60
r set_join 20
s aot_names aot_names.sh
r reducers_stop 20
r multifn_order 40
s first_use start/start.sh "map.ser rec.ser" "map.ser var" "map.ser genclass" "rec.ser var"
r underive 20
r cause_cycle 60
r odd_exceptions 60
# the order forced; not bugs or known
for n in det_1_commit_deadlock det_3_delay det_4_lazy det_5_range det_9_extend det_10_multifn; do r $n 70; done
for n in compat merge_pair drop_large big_index; do r $n 40; done
