# Specular Lite report: Clojure's concurrent and stateful machinery

- Target: `/Users/pfeodrippe/dev/specular-clojure/clojure`, upstream master `fa861c4e` (2026-12-04, 1.13.0-master-SNAPSHOT, the same code as the release 1.13.0-alpha12, only two build commits later). Clojure's sources were not changed. Everything was also run on the released 1.12.6 jar.
- Run: 2026-12-23, started 14:54:58, ended 15:49:42 (EST). JDK 23, macOS on ARM, `ActiveProcessorCount=4` for reproductions.
- **Trace validation was not performed.** The models were written from the code by reading, and tied to it by reproducing their counterexamples.
- No reproduction changes Clojure or injects a pause into it. Most just run threads until the race occurs. `lost_sends_det` and `commute_skew` make one conflict certain with a second thread in the user's own code.
- Counts of races below come from the saved run and differ between runs by several times.

Commands below use

    CLJ=/Users/pfeodrippe/dev/specular-clojure/clojure/.specular-lite/clojure-2026-12-23

`$CLJ/repro/run.sh SECONDS FILE [ARGS]` runs a file on the unmodified build; put `CLJ_CLASSES=~/.m2/repository/org/clojure/clojure/1.12.6/clojure-1.12.6.jar` before it to use the release. `$CLJ/repro/all.sh LABEL` runs them all. Outputs of the last run: `logs/final/master-*.txt` and `logs/final/1.12.6-*.txt`.

## 1. Reproduced bugs

"New" means: no ticket in Jira (project CLJ), no question on ask.clojure.org, nothing in `changes.md` or the git log that describes it, by the searches made today. It is not a proof that nobody knows it.

| # | What happens | Where | Severity | Ordinary programs? | New? | 1.12.6 too? |
|---|---|---|---|---|---|---|
| 1 | Two transactions hang for ever at commit | LockingTransaction.java:300, 313, 404 | Critical | yes, if a commute function or validator reads another ref | looks new | yes |
| 2 | Sends of a committed transaction are lost | LockingTransaction.java:371-385 | High | yes, if a ref watch runs a transaction, or throws | looks new (relative of CLJ-1260) | yes |
| 3 | A delay fails for ever with the STM's internal error | Delay.java:42-50 | High | yes, a shared delay that reads refs | looks new | yes |
| 4 | A transaction commits without having done its work | LazySeq.java:80-100 | High | yes, a lazy seq made before `dosync`, read in it | effect looks new, cause known (CLJ-1119, CLJ-2069) | yes |
| 5 | A shared `range` of doubles, ratios or bigints is cut short | Range.java:134-135 | High | yes, one grid used by several threads | looks new (CLJ-1914 fixed only LongRange) | yes |
| 6 | A protocol method fn with metadata throws NullPointerException | Compiler.java:4516, core_deftype.clj:624-640 | High | yes | looks new, **regression in 1.13.0-alpha12** (CLJ-3002) | no, works |
| 7 | `seque` used inside an agent action, another seque or a transaction hangs for ever | core.clj:5708 | High | yes, for users of `seque` | looks new (CLJ-823 fixed half of it) | yes |
| 8 | An agent is stuck for ever after its executor rejected one task | Agent.java:87-103, 258-269 | High | yes, `send-via` with a bounded pool | looks new | yes |
| 9 | Protocol extensions made in two threads: one is lost | core_deftype.clj:847 | High | rarely, needs run-time `extend` in parallel | looks new | yes |
| 10 | A multimethod answers with another thread's hierarchy | MultiFn.java:142-150 | High | rarely, needs a thread-bound `:hierarchy` var | looks new | yes |
| 11 | `requiring-resolve` hangs, then hangs everywhere | core.clj:6351-6357 | High | rarely, needs threads that use it while a namespace loads | looks new | yes |
| 12 | `(catch Throwable ...)` in a transaction: half of it commits | LockingTransaction.java:39, 105, 350 | High | yes, by mistake | looks new, undocumented hazard | yes |
| 13 | An agent action run by the sending thread destroys that thread's bindings | core.clj:2040-2060 | Medium | `send-via` with a caller-runs pool | looks new | yes |
| 14 | `commute` returns a value newer than the transaction's snapshot | LockingTransaction.java:470-483 | Medium | yes | looks new; partly by design | yes |
| 15 | Vars kept in step by watches hang | Var.java:309-317 | Medium | rarely | looks new | yes |
| 16 | `(ref-history-count r)` after `(ensure r)` hangs for ever | Ref.java:208-218 | Medium | rarely | looks new | yes |
| 17 | `process/exec` of a command that reads stdin hangs | process.clj:163-179 | Medium | yes | looks new; arguably by design | yes |
| 18 | Restarting a socket server under its name unregisters the new one | server.clj:121-123 | Medium | tools | looks new | yes |
| 19 | Elements of a lazy seq over an eduction are computed twice | LazySeq.java:52-100 | Low | rarely | looks new | yes |
| 20 | `require ... :reload-all` loads the code inside a transaction | core.clj:6190 | Low | REPL use | looks new | yes |
| 21 | prepl output is unreadable when `*print-length*` is below 5 | server.clj:291-300 | Low | tools | looks new | yes |
| 22 | `set-validator!` accepts while an invalid value is stored | ARef.java:49-52 | Low | rarely | looks new | yes |

### 1. Two transactions hang for ever at commit
- **Cause.** At commit the write locks of the commuted refs are taken one by one and each commute function runs again under them (`LockingTransaction.java:300`); validators run when all locks are held (`:313`). Locks are tried for 100 ms, but a `deref` inside such a function goes to `doGet`, which waits for the other ref's read lock without a limit (`:404`). Two transactions that each hold what the other reads never end, and every other reader of those refs waits too.
- **Promise broken.** clojure.org/reference/refs: "Readers and commuters will never block writers, commuters, or other readers. Writers will never block commuters, or readers." On the mailing list Rich Hickey is quoted with "Clojure's STM and agent mechanisms are deadlock-free" (2009, thread DBkKs7SiPj4); the explanation in thread kk_Bh-oMIvM covers lock order and timeouts, not reads made by commute functions. To be fair: validators are documented as side-effect-free functions of the new value, so the validator shape is weaker evidence than the commute shape.
- **Trigger.** `(dosync (commute a (fn [x] ... @b)))` against `(dosync (commute b (fn [y] ... @a)))`; or two plain `alter`s on refs whose validators read each other (balance <= limit, limit >= balance). Also a lock taken in the commute function that another thread holds while it reads the ref, and, with one transaction alone, `pmap` or `@(future @r)` inside the commute function or validator.
- **Result.** `$CLJ/repro/run.sh 150 $CLJ/repro/stm_deadlock.clj 5` (5 ms between transactions): hang after 69, 16 and 3200 transactions for the three shapes; without the pause after 0 to 19. Controls that read outside the commute function, or use `alter`, ran 38 and 44 million transactions without a hang. `$CLJ/repro/run.sh 90 $CLJ/repro/commute_deadlock.clj` prints the two stacks and shows a third reader blocked. `client_code_locks.clj` shows the one-transaction shapes.
- **Model.** `commit_locks.tla`: violated for commute, validator and a cycle of three; passes when only one side reads, and when the reads are given the same 100 ms limit.
- **Severity: Critical.** Permanent loss of availability for everything that touches the refs; only a restart helps.
- Related question ask/14016 is about sleeping inside transactions, not this.

### 2. Sends of a committed transaction are lost
- **Cause.** Held sends live in a field of the thread's transaction object. After commit it first calls the watches, then dispatches the sends, then clears the list. By then `info` is null, so a `dosync` in a watch runs as a fresh transaction on the same object (`:234-238`); when that one retries or aborts, its `finally` clears the list (`:381-385`) with the outer sends in it. A watch that throws skips the dispatch altogether.
- **Promise broken.** clojure.org/reference/agents: dispatches made in a transaction are held until it commits, and dropped only if it is retried or aborted.
- **Result.** `$CLJ/repro/run.sh 100 $CLJ/repro/lost_sends.clj`: 32,105 of 80,000 sends never ran, no exception anywhere (1.12.6: 27,924; without the watch none). `lost_sends_det.clj` shows one forced conflict (A), an aborted inner transaction (B), a throwing watch (C: `dosync` throws although it committed, and the send is gone) and, with a calling-thread executor, an action run twice plus ConcurrentModificationException (E; that program then ends with exit code 1 because of bug 13). The same kind of loss for agents: `agent_watch_throws.clj`.
- **Model.** `stm.tla`: MC_watch_tx, MC_watch_abort, MC_watch_throws violate SendsExactlyOnce; with a separate list per transaction the check passes.
- **Severity: High.** Silent loss of work that the caller was told is done; limited to refs with such watches.

### 3. A delay fails for ever with the STM's internal error
- **Cause.** `Delay` keeps any Throwable of its body for good. In a transaction the body can be stopped by `RetryEx`, which only means "start again". The transaction starts again, the delay does not.
- **Result.** `$CLJ/repro/run.sh 100 $CLJ/repro/delay_poison.clj`: 3,888 of 20,000 delays with default refs. Afterwards `@d` throws `LockingTransaction$RetryEx` everywhere; in a new transaction it retries 10,000 times and fails with "Transaction failed after reaching retry limit".
- **Model.** MC_delay violated, MC_delay_fixed passes. **Severity: High**, a shared delay is dead until restart.

### 4. A transaction commits without having done its work
- **Cause.** `LazySeq.realize` gives up its body's result or its cleared locals when the realization is interrupted by `RetryEx`; the second attempt sees an empty seq (CLJ-1119 and CLJ-2069 describe this for ordinary exceptions). A seq made before `dosync` and first read inside it is therefore empty after a retry.
- **Result.** `$CLJ/repro/run.sh 100 $CLJ/repro/lazy_in_tx.clj`: 156 of 5,000 transactions committed, without an exception, and paid 0 of 10 accounts. **Model.** MC_lazy_fault violates NoSilentEmpty. **Severity: High.**

### 5. A shared `range` of doubles, ratios or bigints is cut short
- **Cause.** `forceChunk` writes `_chunk` before `_chunkNext` but other threads test only `_chunk`; one that comes between sees "no more chunks", and `next` stores that. CLJ-1914 swapped the two writes in LongRange in 2016, not here.
- **Result.** `$CLJ/repro/run.sh 150 $CLJ/repro/range_race.clj`: 24 of 20,000 shared `(range 0.0 300.0)`, 27 ratio and 17 bigint ranges cut short for some reader; 18 and 11 of the last two stayed short for every later reader (in an earlier run also 67 of the doubles); long ranges none. `range_pmap.clj`, the ordinary shape (`pmap` over one grid): 25 of 20,000 rounds had a task that silently worked on only part of the 200 points. **Model.** MC_range and MC_range_later violated, MC_range_fixed passes. **Severity: High.**

### 6. A protocol method fn with metadata throws NullPointerException (1.13.0-alpha12)
- **Cause.** Since commit 8481a107 (CLJ-3002) `with-meta` on any compiled fn makes a new instance of its class and copies the closed-over values, but not the public field `__methodImplCache`, which protocol method fns read on every call. 1.12 wrapped the original fn instead.
- **Result.** `$CLJ/repro/run.sh 30 $CLJ/repro/protocol_fn_meta.clj`: `((vary-meta area assoc :traced true) (->Circle 2))` throws, also for inline implementations and for `datafy` and `inst-ms*`. Works on 1.12.6. Deterministic. **Severity: High**, any call through such a fn fails.

### 7. `seque` used inside an agent action hangs for ever
- **Cause.** `seque` starts its producer with `send-off` (`core.clj:5708`). In an agent action that send is held until the action ends, but the action waits for the first element. CLJ-823 added `release-pending-sends` only after an element was taken. In a transaction the send waits for the commit.
- **Result.** `$CLJ/repro/run.sh 60 $CLJ/repro/seque_nested.clj`: `(seque 10 (map total xs))` hangs every time when `total` itself uses `seque`. `seque_action.clj`: plain use in an action, in `dosync`. Deterministic. **Severity: High.**

### 8. An agent is stuck for ever after one rejected task
- **Cause.** The action is put at the head of the queue, then handed to the executor. `Action.execute` catches the rejection and only tells an `:error-handler`, if there is one. The queue is never empty again, so no later send starts anything, on any executor.
- **Result.** `$CLJ/repro/run.sh 60 $CLJ/repro/agent_reject.clj` (2 threads, queue of 8, default policy): 42 of 50 agents stuck with 838 actions, senders saw 0 exceptions, `agent-error` nil, `await-for` false, `restart-agent` refuses. **Model.** MC_agent_reject violated. **Severity: High.**

### 9. Protocol extensions made in two threads: one is lost
- **Cause.** `extend` updates the protocol map atomically, then rebuilds the method fns from the map *it* got back. The slower thread installs the older map. `extends?` says true, calls throw "No implementation of method", until the next `extend`.
- **Result.** `$CLJ/repro/run.sh 100 $CLJ/repro/extend_race.clj`: 16 of 20,000 rounds. **Model.** MC_extend violated, MC_extend_fixed passes. **Severity: High**, permanent for the process, but few programs extend in parallel.

### 10. A multimethod answers with another thread's hierarchy
- **Cause.** `getMethod` compares the cached hierarchy with the caller's, then reads the method cache in a second step; another thread may have refilled it for its own hierarchy between the two.
- **Result.** `$CLJ/repro/run.sh 90 $CLJ/repro/multifn_hier.clj`: with `:hierarchy #'*h*` bound per thread, 251 and 249 of 2,000,000 calls got the other thread's method (`:guest` treated as `:admin`). One global hierarchy is fine (MC_mf_global passes, MC_mf_bound violated). CLJ-2234/2633 are about another race here. **Severity: High**, silently the wrong method, only with thread-bound hierarchies.

### 11. `requiring-resolve` hangs, then hangs everywhere
- **Cause.** It loads under one process-wide monitor. If the namespace being loaded waits for threads that call `requiring-resolve` for something not yet loaded, both wait for ever, and so does every later call that has to load.
- **Result.** `EXTRA_CP=$CLJ/repro/reqlock/src $CLJ/repro/run.sh 90 $CLJ/repro/client_code_locks.clj`, last three lines. The same namespace loads with plain `require`. **Severity: High**, needs a restart, unusual trigger.

### 12. `(catch Throwable ...)` in a transaction: half of it commits
- **Cause.** Restart and barging are signalled by throwing a `RetryEx`, an `Error`. A body that catches it carries on with the write that failed left out, and commits; if it was stopped meanwhile, `dosync` throws "No transaction running".
- **Result.** `$CLJ/repro/run.sh 100 $CLJ/repro/swallow.clj`: two refs always changed together ended at 49,107 and 60,811. Nothing in the docs warns about it. Arguably the user's mistake. **Severity: High** for the consequence.

### 13 to 22, short
- **13.** `binding-conveyor-fn` replaces the thread's binding frame and does not put it back. `$CLJ/repro/run.sh 60 $CLJ/repro/caller_runs.clj` (pool with `CallerRunsPolicy`): 200 of 200 calls threw "Pop without matching push"; the outer binding of the sender is lost. CLJ-2619 is the related leak. Medium.
- **14.** `$CLJ/repro/run.sh 60 $CLJ/repro/commute_skew.clj`: two refs that are always equal read as `[0 1]`; `deref`, `commute`, `deref` of one ref gives `[0 1 1]`. Docs: "All reads of Refs will see a consistent snapshot", but also that others may have changed commuted refs. MC_commute violated. Medium.
- **15.** `alterRoot` holds the var's monitor while it runs the function and the watches. `client_code_locks.clj`, line 3; the same with atoms is fine. Medium.
- **16.** `getHistoryCount` takes the write lock while the same thread holds the read lock from `ensure`. `$CLJ/repro/run.sh 60 $CLJ/repro/history_deadlock.clj`; other writers of the ref get no further than retrying until their limit. Medium.
- **17.** `exec` never closes the child's stdin and gives no access to it; `shell/sh` closes it. `$CLJ/repro/run.sh 30 $CLJ/repro/exec_stdin.clj` with `cat`. `:in` is documented as a pipe by default. Medium.
- **18.** The old accept thread removes the name from the registry after the new server took it; `stop-server` then returns nil while the port stays open. `$CLJ/repro/run.sh 100 $CLJ/repro/server_restart.clj`: 30 of 200 restarts (3 on 1.12.6). Medium.
- **19.** `sval` hands out the raw body value, so `(concat [] ids)` and `ids`, with `ids` a lazy seq over an eduction, each iterate it. `$CLJ/repro/run.sh 60 $CLJ/repro/probe2.clj`: 6 calls for 3 elements, the two seqs hold different objects. MC_lazy_iter violated. Low.
- **20.** `EXTRA_CP=$CLJ/repro/reqlock/src $CLJ/repro/run.sh 60 $CLJ/repro/reload_all.clj`: a namespace that calls `await` at top level cannot be loaded with `:reload-all`; its sends wait until the end. Low.
- **21.** `$CLJ/repro/run.sh 60 $CLJ/repro/prepl_print.clj`: after `(set! *print-length* 3)` each reply is `{:tag :ret, :val "3", :ns "user", ...}`, which no reader accepts. Low (prepl is marked alpha).
- **22.** `$CLJ/repro/run.sh 100 $CLJ/repro/validator_race.clj`: validator accepted over an invalid value 8 times (atom) and once (ref) in 200,000. Low.

## 2. Unconfirmed findings
- **Keyword identity** (ask/15073, a user's report on 1.12.4, JDK 25, Shenandoah: two instances of one keyword). `Keyword.intern` and `Util.clearCache` look right by reading. Not reproduced, not tried on that JVM.
- **`letfn*` with a `reify` init** throws IllegalAccessError on master and works on 1.12.6 (`probe2.clj`), a consequence of final closure fields (CLJ-3000). Reproduced, but `letfn*` is not public and `letfn` cannot produce it; not counted as a bug.
- **`merge` of a map and a pair**, `(merge {:a 1} [:b 2])` and `(reduce merge {} {:a 1})`, worked on 1.12.6 and throws on master since 089d4345/555345dc (`merge_pair.clj`). The docstring speaks only of maps, so this is a behaviour change to be aware of, not a broken guarantee. No ticket found.

## 3. Other dispositions
**Seen again, already known:** `seque` hides exceptions (CLJ-2404), lazy seqs after an exception (CLJ-1119, CLJ-2069), unbounded multimethod cache (CLJ-2626: 100,001 entries), `dosync` clears the interrupt flag (CLJ-2909), `reset!` watches (CLJ-1770), `requiring-resolve` sees a load in progress (CLJ-2735), `require` in threads (CLJ-1876), concurrent `with-redefs` (CLJ-1104), `ensure` livelock (CLJ-2301), binding leak in pool threads (CLJ-2619).

**Ruled out:**
- `add-lib`/`sync-deps` blocked by a chatty CLI: `invoke-tool` reads stderr last, but the tool keeps its messages; 700 downloads wrote 0 bytes to stderr.
- `seque` repeating its last elements: 100,000 rounds, and the code drops the state at the end marker.
- `:or` defaults that name sibling bindings (compile error or outer value on master): the maintainers say this is not supported (ask/14478, CLJ-1613).
- Effects inside a `commute` function happen twice: the docstring says the function is applied twice.
- Taps blocked by a slow tap, `await` on failed agents, `iterate` with an impure function: documented.
- Stale dispatch: `cache_stale.clj`, 25 million redefinitions of protocol methods, multimethods, `:default`, vars and 3,000 `derive`s against 3 reading threads, no stale answer.
- Collections: `alias_fuzz.clj` (81,000 runs, colliding hashes, every older version re-checked, 36,000 of them with lookups), `diff_fuzz.clj` (15,000 programs on master, 3,000 of them compared with 1.12.6), `seq_fuzz.clj` (80,000 cases of `drop`, `nthrest`, `partition` and others on 43 kinds of source): no defect. About 300 expressions and 32 serialization round trips compared with 1.12.6: only the differences listed above and intended ones.
- Parallel `eval` (`parallel_eval.clj`, 4 threads, 50,988 forms), `reducers/fold` (`fold_stress.clj`, 6,000 rounds), one prepl with output and taps from many threads (`prepl_load.clj`, 12,000 lines and 1,200 taps): nothing lost or wrong.
- STM core on the real code: `stm_stress.clj`, 40 s, 4 threads: snapshots, counters, `ensure`, send count and send order all right.

**Model artifacts corrected:** a snapshot read in the `commute` variant fell back to a newer version (now retries); comparison of a string with thread ids in `stm.tla`; `extend.tla` and `lazyseq.tla` had missing parentheses. The first STM model assumed that commute functions read only their own ref and so could not show bug 1.

## 4. Models and checks
TLC (tla2tools 1.8.0), breadth first, complete for the given bounds. Logs: `logs/MC_*.log`. A pass says only that for these bounds, for interleavings at the modelled steps, with sequentially consistent memory. "tries" is the number of attempts per transaction, "hist" the ref history limit.

| Config | Bounds | Result | States generated / distinct |
|---|---|---|---|
| MC_core2 | 2 threads, 2 refs, deref, ensure, alter, send, 4 tries, hist 2 | pass | 21,821 / 13,731 |
| MC_core3 | 3 threads, 2 refs, opposite alters, commutes, sends, 3 tries, hist 1 | pass, depth 102 | 100,054,181 / 43,008,309 |
| MC_mix3 | 3 threads, 2 refs, ensure with commute and alter, 3 tries, hist 1 | pass, depth 89 | 8,037,939 / 3,509,132 |
| MC_watch_tx, _abort, _throws | 2 threads, 3 refs, a watch that runs a transaction, aborts, throws | SendsExactlyOnce violated | 34,695 / 21,693 (first) |
| MC_watch_tx_fixed, MC_watch_nested_send | own send list per transaction | pass | 355,659 / 206,931; 52,698 / 29,472 |
| MC_commute, MC_commute_fixed | 2 threads, 2 refs | CommuteSnapshot violated; pass | 1,147 / 698; 5,260 / 3,103 |
| MC_delay, MC_delay_fixed | 2 threads, 2 refs, 1 delay | DelayNotPoisoned violated; pass | 816 / 466; 930 / 534 |
| MC_cl_commute, _validator, _cycle3 | 2, 2, 3 threads and refs, 3 retries | NoWaitCycle violated | 26 / 20; 54 / 35; 53 / 36 |
| MC_cl_oneside, MC_cl_timed | 3 threads, 3 refs, 3 retries | pass | 4,464 / 1,910; 19,495 / 6,577 |
| MC_agent_fail, MC_agent_continue | 3 senders, 5 and 6 sends, 2 failing actions, 2 restarts | pass | 11,269 / 5,908; 20,521 / 9,332 |
| MC_agent_reject | one rejection | AgentNotStuck violated | 17 / 15 |
| MC_range, MC_range_later | 2 threads, 2 chunks of 2 | NoTruncation, StillWholeAfterwards violated | later: 1,954 / 1,174 |
| MC_range_fixed | 2 threads, 3 chunks of 2, writes swapped | pass | 44,222 / 25,128 |
| MC_extend, MC_extend_fixed | 3 types, 2 methods | ExtensionsUsable violated; pass | 2,384 / 1,072; 82 / 61 |
| MC_lazy_ok, MC_lazy_fault_stable | 3 threads, 2 nested seqs, 2 reads each, 0 and 1 fault | pass | 15,211 / 5,619; 101,041 / 37,986 |
| MC_lazy_iter, MC_lazy_fault | the same | OneIteration, NoSilentEmpty violated | 7,224 / 3,074; 321 / 181 |
| MC_mf_global | 3 threads, 2 calls each, 4 hierarchies in turn | pass | 4,686,983 / 1,723,111 |
| MC_mf_bound | 2 threads, own hierarchies | RightMethod violated | 152 / 109 |

Assumptions: the 100 ms lock wait may time out at once; barging decided by age, its 10 ms wait by chance; a stopped transaction's mark on a ref counts as absent. Outside the models: Java memory model effects, interrupts, `ensure` livelock, time.

Coverage of the brief: scenarios 1 to 6, 8 and 10 have configurations above; 7, 9 and 11 were tested directly on the code.

## 5. Not reached
`proxy` under threads (CLJ-2201 is known), namespaces loaded in parallel (known to be unsafe, CLJ-1876), `pprint` sharing one writer between threads, sessions of a stopped socket server, other JVMs and garbage collectors, weak-memory effects. Clojure's own test suite was not run. The run ended early because the subjects left were known, documented or not on ordinary paths.

## 6. Files
`modeling-brief.md`, `progress.md`, `models/` (specs and configurations, `gen_stm.py` writes those of `stm.tla`), `check.sh` (runs one check), `logs/`, `repro/`.
