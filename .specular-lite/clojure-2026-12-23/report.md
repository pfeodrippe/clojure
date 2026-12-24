# Specular Lite report: Clojure

- **Target.** The clone this folder is in: upstream master `fa861c4e` (2026-12-04, 1.13.0-master-SNAPSHOT, the same code as the release 1.13.0-alpha12). Clojure's sources were not changed. All reproductions were also run on 1.12.8, the current stable release: a bug that is there too affects programs today, one that isn't came with 1.13. The long comparisons in section 4 and the runs on other JVMs used 1.12.6 or master; the sources of 1.12.8 differ from 1.12.6 only in what happens when a function is read back from Java serialization, and all reproductions gave the same verdicts on both.
- **Run.** 2026-12-23 (EST), 14:54:58 to 15:49:42, 16:02:07 to 16:16 and 18:44:59 to 21:15:46. JDK 23, macOS on ARM, 4 processors for the reproductions.
- **47 bugs** reproduced on the unmodified build, without any change to Clojure or pause injected into it. 40 of them are in 1.12.8 too, 7 are only in 1.13 (6, 23 to 27 and 29).
- **Look first at** 1 and 23 (critical; 23 is a regression in the coming 1.13), then 2 to 5, 6 (another regression), 32, 36, 44 and 45.
- The models of the STM and of lazy seqs were checked against recorded executions of the real code (section 5).
- Counts of races come from one saved run and differ between runs by several times.

`repro/run.sh SECONDS FILE [ARGS]` runs a program on the unmodified build. Put `CLJ_CLASSES=<clojure-1.12.8.jar>` before it to use the release. Java comes from `JAVA_HOME` or `PATH`, the other jars from `CLJ_DEPS` (default: `classpath.txt` beside the clone). `repro/all.sh LABEL` runs all reproductions; the outputs of the last run are `logs/final/master-*.txt`, `1.12.8-*.txt` and `1.12.6-*.txt`. Paths in this report start at this folder.

"New" means that I found no ticket (Jira project CLJ), no question on ask.clojure.org and nothing in `changes.md`, the git log or a web search that describes it. It is not a proof that nobody knows it: the site's own search missed at least one question that a web search then found.

## 1. Reproduced bugs

| # | What happens | Where | Severity | Ordinary programs? | New? | 1.12.8 too? |
|---|---|---|---|---|---|---|
| 1 | Two transactions hang for ever at commit | LockingTransaction.java:300, 313, 404 | Critical | yes, if a commute function or validator reads another ref | new | yes |
| 2 | Sends of a committed transaction are lost | LockingTransaction.java:371-385 | High | yes, if a ref watch runs a transaction, or throws | new (relative of CLJ-1260) | yes |
| 3 | A delay fails for ever with the STM's internal error | Delay.java:42-50 | High | yes, a shared delay that reads refs | new | yes |
| 4 | A transaction commits without having done its work | LazySeq.java:80-100 | High | yes, a lazy seq made before `dosync`, read in it | effect looks new, cause known (CLJ-1119, CLJ-2069) | yes |
| 5 | A shared `range` of doubles, ratios or bigints is cut short | Range.java:134-135 | High | yes, one grid used by several threads | new (CLJ-1914 fixed only LongRange) | yes |
| 6 | A protocol method fn with metadata throws NullPointerException | Compiler.java:4516, core_deftype.clj:624-640 | High | yes | new, **regression in 1.13.0-alpha12** (CLJ-3002) | no, works |
| 7 | `seque` used inside an agent action, another seque or a transaction hangs for ever | core.clj:5708 | High | yes, for users of `seque` | new (CLJ-823 fixed half of it) | yes |
| 8 | An agent is stuck for ever after its executor rejected one task | Agent.java:87-103, 258-269 | High | yes, `send-via` with a bounded pool | new | yes |
| 9 | Protocol extensions made in two threads: one is lost | core_deftype.clj:847 | High | rarely, needs run-time `extend` in parallel | new | yes |
| 10 | A multimethod answers with another thread's hierarchy | MultiFn.java:142-150 | High | rarely, needs a thread-bound `:hierarchy` var | new | yes |
| 11 | `requiring-resolve` hangs, then hangs everywhere | core.clj:6351-6357 | High | rarely, needs threads that use it while a namespace loads | new | yes |
| 12 | `(catch Throwable ...)` in a transaction: half of it commits | LockingTransaction.java:39, 105, 350 | High | yes, by mistake | new, undocumented hazard | yes |
| 13 | An agent action run by the sending thread destroys that thread's bindings | core.clj:2040-2060 | Medium | `send-via` with a caller-runs pool | new | yes |
| 14 | `commute` returns a value newer than the transaction's snapshot | LockingTransaction.java:470-483 | Medium | yes | new; partly by design | yes |
| 15 | Vars kept in step by watches hang | Var.java:309-317 | Medium | rarely | new | yes |
| 16 | `(ref-history-count r)` after `(ensure r)` hangs for ever | Ref.java:208-218 | Medium | rarely | new | yes |
| 17 | `process/exec` of a command that reads stdin hangs | process.clj:163-179 | Medium | yes | new; arguably by design | yes |
| 18 | Restarting a socket server under its name unregisters the new one | server.clj:121-123 | Medium | tools | new | yes |
| 19 | Elements of a lazy seq over an eduction are computed twice | LazySeq.java:52-100 | Low | rarely | new | yes |
| 20 | `require ... :reload-all` loads the code inside a transaction | core.clj:6190 | Low | REPL use | new | yes |
| 21 | prepl output is unreadable when `*print-length*` is below 5 | server.clj:291-300 | Low | tools | new | yes |
| 22 | `set-validator!` accepts while an invalid value is stored | ARef.java:49-52 | Low | rarely | new | yes |
| 23 | `bigdec` of a long loses digits | core.clj:3711 | Critical | yes, amounts and ids above 2^53 | danger named in a comment on CLJ-2930, **regression in 1.13.0-alpha7** | no, works |
| 24 | A type hint on a macro call around `recur` or `set!` stops compilation | Compiler.java:7609-7613 | Medium | rarely | new, **regression in 1.13.0-alpha10** | no, works |
| 25 | `:or` takes the default of another binding | core.clj, `destmap*` | Low | rarely | new, **regression in 1.13** | no, works |
| 26 | `io/copy` between a File and a Path throws | java/io.clj, `do-copy` | Medium | yes, for users of the new Path support | new, 1.13.0-alpha12 | no such feature |
| 27 | `into` and `update-vals` drop the metadata of collections from other libraries | core.clj, `into` | Medium | yes, with core.rrb-vector and others | new, **regression in 1.13.0-alpha9** | no, works |
| 28 | `edn/read-string` of a tag that starts above character 255: ArrayIndexOutOfBounds | EdnReader.java, `dispatchMacros` | Low | rarely | new half of CLJ-2623 | yes |
| 29 | `selector` accepts what is not a map | core.clj:8528 | Low | yes | new, 1.13.0-alpha8 | no such function |
| 30 | A lazy result that prints from other threads hangs a prepl, and all taps | core/server.clj:289-300 | High | tools | new | yes |
| 31 | `alter-var-root` and `alter-meta!` hang with code that reads the same var | Var.java:278-317, AReference.java:26, 30 | Medium | rarely | hang new, contention CLJ-1888 | yes |
| 32 | `commute` throws "Transaction failed after reaching retry limit" after 5 ms | LockingTransaction.java:293-296 | High | yes, if a writer of the ref is slow for a moment | new | yes |
| 33 | A transaction that ensures and one that alters keep each other from finishing, for seconds or longer | LockingTransaction.java:161-173, 363-365 | Medium | rarely | new cause (CLJ-2301 is another) | yes |
| 34 | `pprint` repeats pieces of its output | pprint/pretty_writer.clj:116-118, 404-416 | Low to medium | yes, `pmap` that prints | new | yes |
| 35 | `requiring-resolve` and `require` hang when the code is compiled ahead of time | core.clj:6357 | Medium | rarely | new | yes |
| 36 | After `proxy-super` in two threads the proxy's method is lost for good | core_proxy.clj:389-394 | High | yes, a proxy used by several threads | known in part (CLJ-2201) | yes |
| 37 | `case` with the constant 2147483647 doesn't compile | Compiler.java:9491, core.clj:6960-6967 | Low | rarely | new | yes |
| 38 | Subtracting `Long/MIN_VALUE` throws although the result fits | Numbers.java:162-165 | Low | rarely | new | yes |
| 39 | `set/join` with a key map: an unrelated row changes the result | set.clj:134-144 | Medium | yes, if both sides share an attribute | no ticket; a fork names it | yes |
| 40 | After AOT compilation a function runs another function's code | Compiler.java:4577-4585 | Medium | yes, `a-b` and `a_b` in one namespace | known in part | yes |
| 41 | `r/flatten` doesn't stop at `reduced` | core/reducers.clj:174-188 | Low | rarely | new (CLJ-1160 fixed `mapcat`) | yes |
| 42 | `:param-tags` can't name most methods of `StringBuilder` | Compiler.java:1329 | Low to medium | yes | new | yes |
| 43 | On virtual threads `alter-var-root` can stop every virtual thread | Var.java:309 | Low to medium | rarely, JDK 21 to 23 | standstill new, pinning known (CLJ-2804) | yes |
| 44 | A multimethod on classes works in one run and throws in the next | MultiFn.java:170-183 | Medium to high | yes, with interfaces that share a parent | cause known (ask/13106) | yes |
| 45 | The first use of Clojure in two threads at once hangs a Java program | RT.java:338, Numbers.java:965 | High | Java programs that read serialized Clojure data | known outside (FLINK-12620) | yes |
| 46 | `underive` throws because of an unrelated relation | core.clj:5932-5951 | Low to medium | rarely | new | yes |
| 47 | An exception with a cycle of causes is never reported: the REPL hangs, `clojure.test` writes without end | core_print.clj:494-496, stacktrace.clj:24, 78, main.clj:44 | Medium | rarely, needs such an exception from a library | new | yes |

## 2. The bugs one by one

### 1. Two transactions hang for ever at commit
- **Cause.** At commit the write locks of the commuted refs are taken one by one and each commute function runs again under them (`LockingTransaction.java:300`); validators run when all locks are held (`:313`). Locks are tried for 100 ms, but a `deref` inside such a function goes to `doGet`, which waits for the other ref's read lock without a limit (`:404`). Two transactions that each hold what the other reads never end, and every other reader of those refs waits too.
- **Promise broken.** clojure.org/reference/refs: "Readers and commuters will never block writers, commuters, or other readers. Writers will never block commuters, or readers." On the mailing list Rich Hickey is quoted with "Clojure's STM and agent mechanisms are deadlock-free" (2009, thread DBkKs7SiPj4); the explanation in thread kk_Bh-oMIvM covers lock order and timeouts, not reads made by commute functions. To be fair: validators are documented as side-effect-free functions of the new value, so the validator shape is weaker evidence than the commute shape.
- **Trigger.** `(dosync (commute a (fn [x] ... @b)))` against `(dosync (commute b (fn [y] ... @a)))`; or two plain `alter`s on refs whose validators read each other (balance <= limit, limit >= balance). Also a lock taken in the commute function that another thread holds while it reads the ref, and, with one transaction alone, `pmap` or `@(future @r)` inside the commute function or validator.
- **Result.** `repro/run.sh 150 repro/stm_deadlock.clj 5` (5 ms between transactions): hang after 119, 2 and 334 transactions for the three shapes; without the pause after 0 to 19. Controls that read outside the commute function, or use `alter`, never hang (without the pause 38 and 44 million transactions). `repro/run.sh 90 repro/commute_deadlock.clj` prints the two stacks and shows a third reader blocked. `client_code_locks.clj` shows the one-transaction shapes.
- **Model.** `commit_locks.tla`: violated for commute, validator and a cycle of three; passes when only one side reads, and when the reads are given the same 100 ms limit.
- **Severity: Critical.** Permanent loss of availability for everything that touches the refs; only a restart helps.
- Related question ask/14016 is about sleeping inside transactions, not this.

### 2. Sends of a committed transaction are lost
- **Cause.** Held sends live in a field of the thread's transaction object. After commit it first calls the watches, then dispatches the sends, then clears the list. By then `info` is null, so a `dosync` in a watch runs as a fresh transaction on the same object (`:234-238`); when that one retries or aborts, its `finally` clears the list (`:381-385`) with the outer sends in it. A watch that throws skips the dispatch altogether.
- **Promise broken.** clojure.org/reference/agents: dispatches made in a transaction are held until it commits, and dropped only if it is retried or aborted.
- **Result.** `repro/run.sh 100 repro/lost_sends.clj`: 30,450 of 80,000 sends never ran, no exception anywhere (1.12.8: 25,322; without the watch none). `lost_sends_det.clj` shows one forced conflict (A), an aborted inner transaction (B), a throwing watch (C: `dosync` throws although it committed, and the send is gone) and, with a calling-thread executor, an action run twice plus ConcurrentModificationException (E; that program then ends with exit code 1 because of bug 13). The same kind of loss for agents: `agent_watch_throws.clj`.
- **Model.** `stm.tla`: MC_watch_tx, MC_watch_abort, MC_watch_throws violate SendsExactlyOnce; with a separate list per transaction the check passes.
- **Severity: High.** Silent loss of work that the caller was told is done; limited to refs with such watches.

### 3. A delay fails for ever with the STM's internal error
- **Cause.** `Delay` keeps any Throwable of its body for good. In a transaction the body can be stopped by `RetryEx`, which only means "start again". The transaction starts again, the delay does not.
- **Result.** `repro/run.sh 100 repro/delay_poison.clj`: 3,248 of 20,000 delays with default refs. Afterwards `@d` throws `LockingTransaction$RetryEx` everywhere; in a new transaction it retries 10,000 times and fails with "Transaction failed after reaching retry limit".
- **Model.** MC_delay violated, MC_delay_fixed passes. **Severity: High**, a shared delay is dead until restart.

### 4. A transaction commits without having done its work
- **Cause.** `LazySeq.realize` gives up its body's result or its cleared locals when the realization is interrupted by `RetryEx`; the second attempt sees an empty seq (CLJ-1119 and CLJ-2069 describe this for ordinary exceptions). A seq made before `dosync` and first read inside it is therefore empty after a retry.
- **Result.** `repro/run.sh 100 repro/lazy_in_tx.clj`: 196 of 5,000 transactions committed, without an exception, and paid 0 of 10 accounts. **Model.** MC_lazy_fault violates NoSilentEmpty. **Severity: High.**

### 5. A shared `range` of doubles, ratios or bigints is cut short
- **Cause.** `forceChunk` writes `_chunk` before `_chunkNext` but other threads test only `_chunk`; one that comes between sees "no more chunks", and `next` stores that. CLJ-1914 swapped the two writes in LongRange in 2016, not here.
- **Result.** `repro/run.sh 150 repro/range_race.clj`: 57 of 20,000 shared `(range 0.0 300.0)`, 9 ratio and 12 bigint ranges cut short for some reader; 14, 5 and 5 of them stayed short for every later reader; long ranges none. `range_pmap.clj`, the ordinary shape (`pmap` over one grid): 39 of 20,000 rounds had a task that silently worked on only part of the 200 points. **Model.** MC_range and MC_range_later violated, MC_range_fixed passes. **Severity: High.**

### 6. A protocol method fn with metadata throws NullPointerException (1.13.0-alpha12)
- **Cause.** Since commit 8481a107 (CLJ-3002) `with-meta` on any compiled fn makes a new instance of its class and copies the closed-over values, but not the public field `__methodImplCache`, which protocol method fns read on every call. 1.12 wrapped the original fn instead.
- **Result.** `repro/run.sh 30 repro/protocol_fn_meta.clj`: `((vary-meta area assoc :traced true) (->Circle 2))` throws, also for inline implementations and for `datafy` and `inst-ms*`. Works on 1.12.8. Deterministic. **Severity: High**, any call through such a fn fails.

### 7. `seque` used inside an agent action hangs for ever
- **Cause.** `seque` starts its producer with `send-off` (`core.clj:5708`). In an agent action that send is held until the action ends, but the action waits for the first element. CLJ-823 added `release-pending-sends` only after an element was taken. In a transaction the send waits for the commit.
- **Result.** `repro/run.sh 60 repro/seque_nested.clj`: `(seque 10 (map total xs))` hangs every time when `total` itself uses `seque`. `seque_action.clj`: plain use in an action, in `dosync`. Deterministic. **Severity: High.**

### 8. An agent is stuck for ever after one rejected task
- **Cause.** The action is put at the head of the queue, then handed to the executor. `Action.execute` catches the rejection and only tells an `:error-handler`, if there is one. The queue is never empty again, so no later send starts anything, on any executor.
- **Result.** `repro/run.sh 60 repro/agent_reject.clj` (2 threads, queue of 8, default policy): 42 of 50 agents stuck with 838 actions, senders saw 0 exceptions, `agent-error` nil, `await-for` false, `restart-agent` refuses. **Model.** MC_agent_reject violated. **Severity: High.**

### 9. Protocol extensions made in two threads: one is lost
- **Cause.** `extend` updates the protocol map atomically, then rebuilds the method fns from the map *it* got back. The slower thread installs the older map. `extends?` says true, calls throw "No implementation of method", until the next `extend`.
- **Result.** `repro/run.sh 100 repro/extend_race.clj`: 44 of 20,000 rounds. **Model.** MC_extend violated, MC_extend_fixed passes. **Severity: High**, permanent for the process, but few programs extend in parallel.

### 10. A multimethod answers with another thread's hierarchy
- **Cause.** `getMethod` compares the cached hierarchy with the caller's, then reads the method cache in a second step; another thread may have refilled it for its own hierarchy between the two.
- **Result.** `repro/run.sh 90 repro/multifn_hier.clj`: with `:hierarchy #'*h*` bound per thread, 349 and 330 of 2,000,000 calls got the other thread's method (`:guest` treated as `:admin`). One global hierarchy is fine (MC_mf_global passes, MC_mf_bound violated). CLJ-2234/2633 are about another race here. **Severity: High**, silently the wrong method, only with thread-bound hierarchies.

### 11. `requiring-resolve` hangs, then hangs everywhere
- **Cause.** It loads under one process-wide monitor. If the namespace being loaded waits for threads that call `requiring-resolve` for something not yet loaded, both wait for ever, and so does every later call that has to load.
- **Result.** `EXTRA_CP=repro/reqlock/src repro/run.sh 90 repro/client_code_locks.clj`, last three lines. The same namespace loads with plain `require`. **Severity: High**, needs a restart, unusual trigger.

### 12. `(catch Throwable ...)` in a transaction: half of it commits
- **Cause.** Restart and barging are signalled by throwing a `RetryEx`, an `Error`. A body that catches it carries on with the write that failed left out, and commits; if it was stopped meanwhile, `dosync` throws "No transaction running".
- **Result.** `repro/run.sh 100 repro/swallow.clj`: two refs always changed together ended at 50,242 and 61,372. Nothing in the docs warns about it. Arguably the user's mistake. **Severity: High** for the consequence.

### 13 to 22, short
- **13.** `binding-conveyor-fn` replaces the thread's binding frame and does not put it back. `repro/run.sh 60 repro/caller_runs.clj` (pool with `CallerRunsPolicy`): 200 of 200 calls threw "Pop without matching push"; the outer binding of the sender is lost. CLJ-2619 is the related leak. Medium.
- **14.** `repro/run.sh 60 repro/commute_skew.clj`: two refs that are always equal read as `[0 1]`; `deref`, `commute`, `deref` of one ref gives `[0 1 1]`. Docs: "All reads of Refs will see a consistent snapshot", but also that others may have changed commuted refs. MC_commute violated. Medium.
- **15.** `alterRoot` holds the var's monitor while it runs the function and the watches. `client_code_locks.clj`, line 3; the same with atoms is fine. Medium.
- **16.** `getHistoryCount` takes the write lock while the same thread holds the read lock from `ensure`. `repro/run.sh 60 repro/history_deadlock.clj`; other writers of the ref get no further than retrying until their limit. Medium.
- **17.** `exec` never closes the child's stdin and gives no access to it; `shell/sh` closes it. `repro/run.sh 30 repro/exec_stdin.clj` with `cat`. `:in` is documented as a pipe by default. Medium.
- **18.** The old accept thread removes the name from the registry after the new server took it; `stop-server` then returns nil while the port stays open. `repro/run.sh 100 repro/server_restart.clj`: 27 of 200 restarts (16 on 1.12.8). Medium.
- **19.** `sval` hands out the raw body value, so `(concat [] ids)` and `ids`, with `ids` a lazy seq over an eduction, each iterate it. `repro/run.sh 60 repro/probe2.clj`: 6 calls for 3 elements, the two seqs hold different objects. MC_lazy_iter violated. Low.
- **20.** `EXTRA_CP=repro/reqlock/src repro/run.sh 60 repro/reload_all.clj`: a namespace that calls `await` at top level cannot be loaded with `:reload-all`; its sends wait until the end. Low.
- **21.** `repro/run.sh 60 repro/prepl_print.clj`: after `(set! *print-length* 3)` each reply is `{:tag :ret, :val "3", :ns "user", ...}`, which no reader accepts. Low (prepl is marked alpha).
- **22.** `repro/run.sh 100 repro/validator_race.clj`: validator accepted over an invalid value 6 times in 200,000 (atom), once in an earlier run for a ref. Low.

### 23. `bigdec` of an integer goes through `double`
- **Trigger.** `(bigdec 9007199254740993)`, any long, int, short or byte. On master the result is `9007199254740992M`; `(bigdec 1)` is `1.0M`, so `(str (bigdec 5))` is `"5.0"`. No exception, no warning.
- **Cause.** CLJ-2930 (1.13.0-alpha7) changed the clause `(number? x)` of `bigdec` from `(long x)` to `(double x)` to keep the fraction of foreign number types such as Guava's AtomicDouble. The same clause serves Long, Integer, Short and Byte (`core.clj:3711`).
- **Result.** `repro/run.sh 30 repro/bigdec.clj`: 994,291 of 1,000,000 random longs come out changed. 1.12.8: none. `(== 4111111111111111113 (bigdec 4111111111111111113))` is false.
- **Known?** The danger was named in a comment on CLJ-2930 (2026-08-12) and answered with "that is already the current behavior", which holds for types such as AtomicLong (1.12.8 rounds them too) but not for a plain long, where 1.12.8 gives the exact value. The ticket itself is right: 1.12.8 turns a `DoubleAdder` of 1.5 into `1M`, master into `1.5M`. No ticket about the regression.
- **Severity: Critical for a release, regression.** Silent corruption of amounts and ids; `bigdec` is what programs use to avoid exactly this.

### 24. A type hint on a macro call can stop the program from compiling
- **Trigger.** `^String (when c (recur ...))`, also `if-let`, `cond` and so on: "Can only recur from tail position". `^long (loop ... (set! field ...))` in a `deftype` method: "Cannot assign to non-mutable".
- **Cause.** Since 1.13.0-alpha10 the compiler wraps the expansion in `(identity ...)` to carry the hint (`Compiler.java:7609-7613`). The code inside is then an argument, not a tail expression, and a `loop` there is compiled as a closure. 1.12 ignored the hint.
- **Result.** `repro/run.sh 30 repro/macro_hint.clj`: four programs that run on 1.12.6 do not compile.
- **Known?** CLJ-2988 describes the wrapping, not this effect. In 2,096 local jars I found 30 hinted calls of these macros and none with `recur` in it, so it is rare, because the hint had no effect before.
- **Severity: Medium, regression.** Fails at compile time, with a message that does not name the hint.

### 25. `:or` takes the default of another binding when a key is held in a local
- **Trigger.** `(let [k :name, {v k, k :k, :or {k :none}} {}] [v k])` gives `[:none :none]`, 1.12.8 `[nil :none]`. `(let [id :user/id, {id id :or {id 0}} m] id)` does not compile: "Multiple :or defaults for same key".
- **Cause.** Keys are now allowed in `:or`, so `destmap*` looks up both the local and the key expression in it; a key expression that is a symbol matches the default of the binding with that name (`core.clj`, `push1` in `destmap*`).
- **Result.** `repro/run.sh 30 repro/or_symbol.clj`. New. **Severity: Low, regression**, needs a dynamic key with the name of a binding.

### 26. `clojure.java.io/copy` between a File and a Path throws
- **Trigger.** `(io/copy (io/file "a") (io/path "b"))` or the other way round: "No method in multimethod 'do-copy'". The docstring says that input and output may each be a File or a Path. A Path inside a zip file system works with `spit`, `slurp` and `input-stream`, but `copy` throws UnsupportedOperationException, even for String to Path.
- **Cause.** The methods `[File Path]` and `[Path File]` (also `[URL Path]`) are missing; the others go through `.toFile` (`io.clj`, `do-copy`). New in 1.13.0-alpha12 (CLJ-2333), so not a regression.
- **Result.** `repro/run.sh 30 repro/copy_path.clj`. New. **Severity: Medium.**

### 27. `into` drops the metadata of collections from other libraries
- **Trigger.** `(meta (into (with-meta (fv/vector 1 2) {:unit :cm}) [3]))` with core.rrb-vector 0.2.0 is nil on master, `{:unit :cm}` on 1.12.8. The same for clj-tuple and for any own collection with a transient. `update-vals` relies on the same thing.
- **Cause.** Since 1.13.0-alpha9 `into` no longer calls `with-meta`; the transients of Clojure carry the metadata instead (commit 98d735fa). No interface tells other implementations to do so. CLJ-916 had fixed `into` for metadata in 1.4.
- **Result.** `EXTRA_CP=<core.rrb-vector jar> repro/run.sh 30 repro/into_meta.clj`. New. **Severity: Medium, regression**, silent.

### 28. `clojure.edn` cannot read a tag that starts with a character above 255
- **Trigger.** `(clojure.edn/read-string {:readers {'λ inc}} "#λ 1")` throws ArrayIndexOutOfBoundsException, also with `:default`. `#é` works.
- **Cause.** `EdnReader.java` indexes `dispatchMacros[ch]` without a check. CLJ-2623 (1.13.0-alpha8) added the check to `LispReader` only.
- **Result.** `repro/run.sh 30 repro/edn_tag.clj`, same on 1.12.8. The ticket is known, its missing half looks new. **Severity: Low.**

### 29. `selector` accepts arguments that are not maps
- **Trigger.** `((selector {:keys [a] :select s}) 5)` returns `{}`, with `:all` it returns `5`. The docstring says: "Throws an exception if the argument is not a map." Only `:excess` throws, by accident, a ClassCastException.
- **Result.** `repro/run.sh 30 repro/selector_arg.clj`. New in 1.13.0-alpha8 (CLJ-2979), the mismatch looks new. **Severity: Low**, but the function is meant for checking input.

### 30. A lazy result that prints from other threads hangs a prepl, and all taps with it
- **Trigger.** In an `io-prepl` session: `(pmap (fn [x] (Thread/sleep (* 50 x)) (println "item" x) x) (range 20))`. With `doall` around it the same form is fine.
- **Cause.** `io-prepl` turns the returned value into text inside `(locking lock ...)` (`server.clj:289-300`). The text needs the rest of the lazy seq, the seq waits for its futures, and a future that prints needs the same lock for its `:out` message.
- **Result.** `repro/run.sh 60 repro/prepl_print_lock.clj`: the session never answers again. The next `tap>` blocks the one tap thread of the process on that lock too, so from then on **no tap function in the whole program is called** (0 of 3). Same on 1.12.6.
- **New.** Searched: prepl hang, deadlock, lock. **Severity: High for programs with a prepl** (editors, tools), nothing for others.
- The same program shows a smaller fault: output of a lazy result ends up inside the text of the value, `:val "(item 2\n1 item 3\n2 3)"`, instead of in `:out` messages.

### 31. `alter-var-root` holds the lock that the compiler needs for the same var
- **Trigger.** `(alter-var-root #'system start)`, where `start` compiles or loads code that mentions `system` in another thread and waits for it. Also `alter-meta!` functions that read each other's reference: `(alter-meta! a (fn [m] ... (meta b)))` against the opposite.
- **Cause.** `alterRoot`, `commuteRoot`, `bindRoot` (`def`) and `alterMeta` run client code under the monitor of the reference (`Var.java:278-317`, `AReference.java:30`), and `meta` takes the same monitor (`AReference.java:26`). The compiler reads the metadata of each var it meets.
- **Result.** `repro/run.sh 60 repro/var_meta_lock.clj`: three hangs, and compiling `(inc slow)` waits 3 s for an unrelated `alter-var-root` that takes 3 s. With `start` called outside `alter-var-root` it ends. Same on 1.12.6.
- **Known?** CLJ-1888 (open since 2016) is about contention on `meta`, not about hangs. Same family as bug 15. **Severity: Medium.**

### 32. `commute` throws "Transaction failed after reaching retry limit" within 5 ms when another transaction is writing the ref
- **Trigger.** One transaction has done `(alter r inc)` and runs for 20 ms more. In that time `(dosync (commute r inc))` in another thread **throws**. `(dosync (alter r inc))` in its place waits and succeeds. No sleep is needed: two threads that do `(dosync (alter a inc) (commute b inc))` and `(dosync (commute a inc) (alter b inc))` in a loop get the exception a few times per second.
- **Cause.** At commit, a commuted ref with a running writer that may not be barged ends in a bare `throw retryex` (`LockingTransaction.java:293-296`). `alter` and `ensure` call `blockAndBail` there, which waits up to 100 ms for the other transaction. Without the wait 10,000 retries (`RETRY_LIMIT`) take 5 to 8 ms. Barging, which should resolve this, is allowed only after 10 ms (`BARGE_WAIT_NANOS`) and only to the older transaction.
- **Result.** `repro/run.sh 60 repro/commute_retry_limit.clj`: every time for 20, 100 and 500 ms, 10,000 attempts; same on 1.12.8. Any pause of the writing thread on a busy machine is enough, and the waiting thread burns a core.
- **New.** CLJ-2301 is about `ensure` (which waits); ask/14016 shows the same message for 3-second sleeps in a transaction and got the answer "no blocking operations in transactions". No report about `commute` found (searched: commute, retry limit, barge, livelock, LockingTransaction). **Severity: High**: the operation meant for contention is the one that fails, and the change is lost.
- **Found by** trace validation (section 5): a recorded execution in which two transactions stop each other, which the model did not allow.

### 33. A transaction that only ensures and one that only alters can keep each other from finishing
- **Trigger.** Reader: `(dosync (+ (ensure x) (do (work) (ensure y))))`. Writer: `(dosync (alter y inc) (work) (alter x inc))`. With 60 ms and 20 ms of work, started at the same time, neither has committed after 25 s and 196 attempts each. With 20 ms and 10 ms they needed 15.7 s in the saved run and weren't done after 25 s in an earlier one.
- **Cause.** When `ensure` meets a running writer it waits for that transaction (`blockAndBail`, `LockingTransaction.java:161-173`), but the read locks of its earlier ensures are released only in the `finally` of `run` (363-365), after the wait. So the writer that it waits for is waiting for one of those locks. The writer gives up after 100 ms, which wakes the reader, both start again together, and meet again. `ensure` never barges, so age does not help.
- **Result.** `repro/run.sh 110 repro/ensure_livelock.clj`, same on 1.12.8. With `(alter r identity)` in place of `ensure` the same two end in 40 ms. With 1 ms of work they need 100 to 760 ms instead of 2.
- **Known?** CLJ-2301 (open) reports a livelock with `ensure` between two transactions that both ensure and `ref-set`, and explains it by the missing barging. This is another cause: no cross-wise `ensure` is needed, and releasing the ensures before the wait would cure it. The determinismo analysis of Clojure 1.12.6 (2026-11-05) had already found the cost of `ensure` under contention (8 threads: about 100 commits a second instead of 1,160,000) and named the same waits; two transactions are enough for it. **Severity: Medium** (the documented answer to write skew).
- **Found by** the recordings for section 5: one random episode of short transactions was still running after 160 s.

### 34. `pprint` writes pieces of its output twice when other threads print while it runs
- **Trigger.** `(pprint (pmap (fn [x] (println "log" x) x) (range 60)))`. `pprint` binds `*out*` to its pretty writer, `pmap` hands that binding to its futures, so their `println` goes to the same pretty writer.
- **Cause.** The pretty writer writes to the real writer inside `dosync` (`pprint/pretty_writer.clj:116-118`, `404-416`, `436-438`). When two threads meet, a transaction is retried and writes again.
- **Result.** `repro/run.sh 60 repro/pprint_dup.clj`: too many characters in 182 of 200 runs, whole texts twice in 150, none missing. `prn` with the same `pmap`, and `pprint` with a `doall`, are exact in 200 of 200 (lines of different threads mix, which is expected). Same on 1.12.6.
- **Known?** CLJ-1799 (open) wants to replace the refs for speed; it doesn't mention repeated output. **Severity: Low to medium**: output that people and programs read is wrong, without an error.

### 35. `requiring-resolve` can deadlock with a `require` in another thread when the namespaces are compiled
- **Trigger.** An ahead-of-time compiled program. Thread 1 loads `config`, which requires `settings`, whose top level calls `(requiring-resolve 'plugin/handler)`. Meanwhile thread 2 calls `(requiring-resolve 'server/start)`, and `server` requires `config`.
- **Cause.** `requiring-resolve` takes `RT/REQUIRE_LOCK` and then loads (`core.clj:6357`). Loading a compiled namespace runs its code in the static initializer of its `__init` class, under the JVM's lock for that class. Thread 1 has the class and wants `REQUIRE_LOCK`, thread 2 has them the other way round.
- **Result.** `repro/aot_lock.sh SOME_NEW_DIR`: both hang for good, on master and 1.12.8. From source the same program doesn't hang; thread 2 then sees a half-loaded namespace ("No such var: s/handler"), which is known: ask/9893 "Require is not thread safe", CLJ-2735.
- **New** as far as the search shows (requiring-resolve, require thread, load thread safe); CLJ-2437 introduced the lock for asynchronous loads. **Severity: Medium**, `jstack` on the hung program (tried, JDK 23) prints no deadlock report: it shows one thread BLOCKED on the monitor and the other RUNNABLE, "waiting on the Class initialization monitor for aotlock.config__init".

### 36. After `proxy-super` in two threads, the proxy's method is gone from the object for good
- **Trigger.** An object made with `proxy` whose method calls `proxy-super`, used by several threads: a queue, a stream, an executor with `afterExecute`.
- **Cause.** `proxy-call-with-super` reads the map of methods, removes the method, calls, and puts the map it read back (`core_proxy.clj:389-394`). If another thread had already removed the method when it was read, the map without it is put back last.
- **Result.** `repro/run.sh 60 repro/proxy_super.clj`: of 40,000 calls between 9 and 485 (over several runs) ran the proxy's code, and after all threads had ended, ten calls from one thread that the proxy should refuse were all accepted. Same on 1.12.6.
- **Known in part.** CLJ-2201 (open since 2017) describes that other threads skip the method *while* `proxy-super` runs. That it stays lost is not mentioned there. **Severity: High** where the method checks or counts something, and nothing reports it.

### 37. `case` with the constant 2147483647 does not compile
- **Trigger.** `(case n 2147483647 :max :other)`: "ArrayIndexOutOfBoundsException: Index 1 out of bounds for length 1" from the compiler.
- **Cause.** The table is filled by `for(int i=low;i<=high;i++)` (`Compiler.java:9491`); with `high` = `Integer/MAX_VALUE` the counter wraps around. It happens when all constants lie close enough together for a table.
- A second, rarer one: when two constants have the same negative hash, `merge-hash-collisions` uses that hash as the test key (`core.clj:6960-6967`), so a third constant with just that value is lost: `(case -2147483648 2147483648 :a -2147483649 :b -2147483648 :c :none)` gives `:none`.
- **Result.** `repro/run.sh 30 repro/case_forms.clj`, same on 1.12.8. Found by `repro/case_model.clj` (6,000 random forms per seed against `=`). **New** as far as the search shows. **Severity: Low.**
- The same comparison met CLJ-2275 (open: `Integer` and `Long` hash negative numbers differently) in a form that the ticket doesn't have: `(case (int -1) -1 :found "x" :x :none)` gives `:none`, without any vector.

### 38. Subtracting `Long/MIN_VALUE` throws "long overflow" although the result fits
- **Trigger.** `(reduce - [-1 Long/MIN_VALUE])` throws; the answer is 9223372036854775807, and the same `-` on primitive longs gives it. It also throws when the first number is a BigInt, a ratio or a BigDecimal, which can't overflow: `(- 0N Long/MIN_VALUE)` with boxed arguments.
- **Cause.** `Numbers.minus(Object, Object)` adds the negated second number (`Numbers.java:162-165`), and `-Long/MIN_VALUE` is not a long.
- **Result.** `repro/run.sh 30 repro/min_value.clj`, same on 1.12.8. Found by `repro/num_model.clj` (400,000 operations per seed against exact fractions; everything else was right except `(quot Long/MIN_VALUE -1)`, which is CLJ-1254). **New** as far as the search shows (relatives fixed: CLJ-1222, CLJ-1225, CLJ-2694). **Severity: Low.**

### 39. `clojure.set/join` with a key map: an unrelated row changes the result
- **Trigger.** Orders and customers both have a `:name`. `(set/join orders customers {:customer :id})` gives order 1 the name "Ann" while there is one order, and "order one" as soon as a second order is in the table.
- **Cause.** `join` indexes the smaller relation and merges the row of the larger one over it (`set.clj:134-144`), so which side wins for a common attribute that is not a join key depends on the sizes.
- **Result.** `repro/run.sh 20 repro/set_join.clj`, same on 1.12.8. Found by `repro/misc_model.clj`. **No ticket or question found** (set/join, join relation); the fork `tech.droit/fset` says in its docs that it removed this size rule "to provide consistent merging behavior on shared but non-joined keys", so it is known there. The docstring says nothing about such attributes, so a maintainer may call it undefined; that it changes with unrelated data is the fault. **Severity: Medium**, wrong data without an error.

### 40. After AOT compilation a function runs another function's code
- **Trigger.** Two top-level functions of one namespace whose class files get the same name; from source all of these work:
  - `row-count` and `row_count`: after AOT both run `row_count`. **No error, wrong function.**
  - `button` and `Button` on a file system that ignores case (macOS and Windows by default): `NoClassDefFoundError ... (wrong name: names/upper$Button)`.
  - `(defn f ...) (def saved f) (defn f [x] (saved x))`: after AOT `saved` is the second `f`, which calls itself: `StackOverflowError`.
- **Cause.** A top-level fn's class is `ns$munged-name` without a number (`Compiler.java:4577-4585`), so the later class file replaces the earlier one, and nothing checks that.
- **Result.** `repro/aot_names.sh NEW_DIR`, same on 1.12.8. **Known in part**: upper and lower case in a [blog post of 2010](https://cemerick.com/blog/2010/08/19/case-insensitive-filesystems-vs-aot-compiled-clojure.html), dash and underscore in a clojure-dev chat of 2026-02-21 (seen only as a search summary; the page didn't open). CLJ-1330 fixed the same clash for named inner fns. I found no open ticket and nothing on the redefinition. **Severity: Medium**, the first form is silent and appears only in the deployed jar.

### 41. `clojure.core.reducers/flatten` doesn't stop at `reduced`
- **Trigger.** `(into [] (r/take-while pos? (r/flatten [[1 2 -1 3] [4 5]])))` gives `[1 2 4 5]`; with `r/mapcat` or seqs it is `[1 2]`. With an infinite source the reduction never ends.
- **Cause.** `flatten` reduces each inner collection with the outer function (`reducers.clj:174-188`); the inner `reduce` unwraps the `reduced` and the outer one goes on. CLJ-1160 fixed exactly this for `mapcat` in 2013.
- **Result.** `repro/run.sh 20 repro/reducers_stop.clj`, same on 1.12.8. Found by `repro/fold_model.clj`. **New** for `flatten` as far as the search shows. **Severity: Low** (few use reducers today), but the result is wrong without an error.

### 42. `:param-tags` can't name most methods of `StringBuilder`
- **Trigger.** `(mapv ^[] StringBuilder/.length sbs)` or `(^[int] StringBuilder/.setLength sb 0)`: "param-tags [] insufficient to resolve method length in class java.lang.StringBuilder". The same call without the tags works.
- **Cause.** The compiler leaves out all synthetic methods (`Compiler.java:1329`). When a public class inherits from a class that isn't public, its public methods exist *only* as synthetic bridges, so none is left. For `StringBuilder` that is `length`, `setLength`, `charAt`, `setCharAt`, `substring`, `capacity`, `codePointAt`, `chars` and others; libraries with a non-public base class have the same problem.
- **Result.** `repro/run.sh 20 repro/param_tags_bridge.clj`, same on 1.12.8. Found by `repro/method_values.clj`: 19,057 calls of public methods and constructors of 27 JDK classes, tagged, untagged, as values and with hints, against Java reflection; nothing else differed. **New** as far as the search shows. **Severity: Low to medium**: a compile error, and the documented remedy for overloads (`:param-tags`) is what fails.

### 43. On virtual threads `alter-var-root` can stop every virtual thread (JDK 21 to 23)
- **Trigger.** As many virtual threads as there are processors call `alter-var-root` on one var with a function that waits for a value (a delay, lazy seq, promise) which another virtual thread is computing. Nothing goes on, also not in unrelated virtual threads. With `swap!` the same program finishes.
- **Cause.** `alterRoot` runs the function under the var's monitor (`Var.java:309`). On these JDKs a virtual thread that holds or waits for a monitor keeps its carrier thread, so none is left for the one that computes the value. 1.12 replaced the monitors of lazy seqs and delays for this reason (CLJ-2804); `alter-var-root`, `alter-meta!` and `requiring-resolve` (`core.clj:6357`) kept theirs.
- **Result.** `repro/run.sh 30 repro/vthreads_var.clj`: hangs on JDK 23 and 21, on master and 1.12.6; finishes on JDK 24 and 25, where the JVM no longer has this limit. Found by `repro/nesting.clj` with `-Dvt=true`; the other 28 operations never hung there (68,031 programs, 2 carriers, 8 threads). Pinning is **known** in general (CLJ-2804, ask/12991); the standstill through `alter-var-root` I found nowhere. **Severity: Low to medium**, it needs one of those JDKs and a waiting function.

### 44. A multimethod on classes works in one run of the program and throws in the next
- **Trigger.** Methods for an interface, two interfaces that extend it, and one that extends both (or `Collection`, `List`, `Deque`, `LinkedList`). A call with an object of the last kind should use its method; no preference is missing. In about one of three runs it throws "Multiple methods in multimethod ... neither is preferred" instead.
- **Cause.** `findAndCacheBestMethod` compares each entry with the best one *so far* (`MultiFn.java:170-183`) and throws when the two middle interfaces come first. The order is that of a hash map, and classes hash by identity, so it changes with everything that ran before. The other way round it can miss that a preference is missing, and then takes a method where it should throw. Clojure's own `print-method`, `print-dup` and pprint dispatch have no such case among 2,630 classes of the JDK and Clojure (`repro/multifn_core.clj`).
- **Result.** `repro/run.sh 40 repro/multifn_order.clj`: the same definitions made 200 times throw 67 times, on 1.12.8 as well. **Cause known**: ask/13106 describes it for keywords, where a given program at least always behaves the same. That with classes the outcome changes from start to start I found nowhere (CLJ-2656 is about protocols). **Severity: Medium to high**: tests pass and the deployed program fails after a restart.

### 45. The first use of Clojure in two threads at once hangs a Java program for ever
- **Trigger.** A JVM in which Clojure isn't loaded yet. One thread reads a serialized Clojure map and looks up a number in it; another reads a serialized record, calls `Clojure.var`, or makes an object of a `gen-class` class. Both hang, and so does every later use of Clojure in the process.
- **Cause.** The static initializers form a cycle: `Numbers` needs `RT` (`Numbers.java:965`, `RT.MATH_CONTEXT`), and `RT`'s initializer loads `clojure.core`, which hashes numbers and needs `Numbers` (`RT.java:338`, `Util.java:170`). The JVM lets each thread wait for the other's class. `Compiler` and `LispReader` are in the same cycle.
- **Result.** `repro/start/start.sh NEW_DIR "map.ser rec.ser" "map.ser var" "map.ser genclass"`: hangs every time here, with the second thread 0, 1 or 20 ms later, the same on 1.12.8. `Clojure.var`, `Clojure.read`, records and `gen-class` classes among themselves never hung (they all start with `RT`).
- **Known outside Clojure's tracker**: FLINK-12620 ("Deadlock in task deserialization") names this cycle; I found no Clojure ticket or question. **Severity: High** for Java programs that receive Clojure data in several threads (Flink, Spark, Hazelcast and the like); a Clojure program has loaded `RT` before its threads start. Remedy for them: touch `RT` first, once.

### 46. `underive` throws because of a relation that has nothing to do with the one removed
- **Trigger.** A hierarchy that was refined: first `(derive ::square ::shape)`, later `(derive ::square ::rectangle)` with `(derive ::rectangle ::shape)`. All of this is legal. Then `(underive h ::red ::color)`, for an unrelated pair, throws ":user/square already has :user/shape as ancestor".
- **Cause.** `underive` builds the hierarchy again from nothing with `derive`, in the order of a hash map (`core.clj:5932-5951`). `derive` refuses a direct parent that is already an ancestor by a longer way, so the same relations are legal in one order and not in another.
- **Result.** `repro/run.sh 20 repro/underive.clj`: with random names 1,028 of 2,000 such hierarchies throw, same on 1.12.8. The hierarchy stays as it was, the relation can't be removed. ask/12878 asks why the order of `derive` matters (not answered); that `underive` breaks on it I found nowhere. **Severity: Low to medium**, few programs call `underive`.
- Found by `repro/dispatch_model.clj`.

### 47. An exception with a cycle of causes is never reported
- **Trigger.** Exception `a` caused by `b`, and `b` caused by `a`; legal in Java, whose own `printStackTrace` ends and prints "CIRCULAR REFERENCE". I made the exception by hand (`initCause`) and have no count of libraries that throw such ones.
- **Cause.** `Throwable->map` (`core_print.clj:494-496`), `clojure.stacktrace` (`stacktrace.clj:24, 78`), `clojure.repl/pst` (`repl.clj:259`) and `clojure.main/root-cause` (`main.clj:44`) follow `getCause` without an end.
- **Result.** `repro/run.sh 60 repro/cause_cycle.clj`, same on 1.12.8: a test that fails with such an exception makes `clojure.test` write without end; the REPL doesn't come back after the exception; `(prn e)` neither. A program run with `clojure.main` that dies of it fills the heap first (18 s with 300 MB) and then reports only "OutOfMemoryError: Java heap space", not the real exception.
- **A smaller relative.** `(throw (ex-info "limit reached" (sorted-map "account" 7)))` is reported as "ClassCastException: String cannot be cast to Keyword" by the REPL, `clojure.main`, `prn` and `pst`, because `Throwable->map` looks up `:clojure.error/phase` in the data (`core_print.clj:506`) and a sorted map compares that keyword with its own keys. Message and data are lost. `repro/odd_exceptions.clj` runs 15 tools on 16 unusual exceptions (no stack trace, no message, 3,000 causes and so on); this is the only other one that fails, apart from data that throws when printed.
- **New** as far as the search shows (circular or cyclic cause, Throwable->map, root-cause; also on the web). **Severity: Medium**: rare, but the error report is what gets lost.

### Reproductions that force the order
For the races 1, 3, 4, 5, 9 and 10 there are also programs that force the order with latches or a watch in user code only, so that they fail every time, on any machine, in seconds: `det_1_commit_deadlock.clj`, `det_3_delay.clj`, `det_4_lazy.clj`, `det_5_range.clj`, `det_9_extend.clj`, `det_10_multifn.clj` (`repro/run.sh 70 repro/FILE`); `lost_sends_det.clj` does it for bug 2. Bug 9 even happens in one thread, with a watch on the protocol's var. For bug 5 no user code runs between the two writes in `Range.java:134-135`, so it can't be forced from outside; that program repeats until the first wrong reading (a few thousand rounds, below a second here).

## 3. Not counted as bugs
### Results that changed since 1.12 without being named
`repro/run.sh 30 repro/compat.clj` prints them. I don't count them as bugs, because the old behaviour was not promised.
- `merge` with a pair or a map entry: `(apply merge {} [[:a 1]])` gave `{:a 1}`, now throws "Don't know how to create ISeq from: Keyword". The new tests of CLJ-2981 want an exception for other non-map values but don't mention pairs.
- `(merge nil m)` returns `m` itself: a `java.util.HashMap` stays mutable and shared, and `assoc` on the result throws.
- `select-keys` takes the key from the key list, not from the map, although the docstring says "those entries in map".
- Sets are now `ILookup`: a multimethod on `class` with methods for `ILookup` and `java.util.Set` throws "Multiple methods match" for sets, and a protocol extended to `ILookup` and `java.util.Collection` picks `ILookup`.
- A default in `:or` that names another binding of the same map no longer compiles. The docs never allowed it (ask/9746), but **metosin/reitit-ring 0.7.2 does it** (`reitit/ring.cljc:235`) and no longer loads. The current reitit source does not do it.
- `letfn*` with a `reify` init throws IllegalAccessError on master and works on 1.12.6 (`probe2.clj`), a consequence of final closure fields (CLJ-3000). `letfn*` is not public and `letfn` can't produce it.

### Known already, seen again
- `drop`, `nthrest`, `nthnext` with `n` above `Integer/MAX_VALUE` throw on vectors, ranges, strings, repeats and small maps (`repro/drop_large.clj`). **CLJ-2787 is closed as "Fixed", but the change is in neither master nor 1.12.8**; 1.11 returns `()`. A limit of `Long/MAX_VALUE` or `##Inf` meets it.
- `get`, `contains?`, `find`, `assoc` on vectors, strings and arrays cut an index to 32 bits: `(contains? [:a] 4294967296)` is true, `(assoc [:a :b] 4294967296 :x)` changes element 0 (`repro/big_index.clj`; ask/11080, answered with "undefined").
- Parallel streams and split spliterators of vectors give wrong elements (CLJ-3009). On sorted sets, sorted maps and `PersistentQueue` the spliterator does not say that it is ordered, so `findFirst` and `takeWhile` on a parallel stream need not start at the front (`repro/splits.clj`; no ticket found, Java allows it).
- `zip/insert-left`, `insert-right` and `remove` at the top throw, but not after an `edit` or `replace` there: the insertion is lost, or the whole tree is gone (CLJ-2762 names the insertions).
- `(defn ^long f [^long x])` called with a direct link: AbstractMethodError (CLJ-1533). `try` in a `loop` in a `try` (CLJ-2521), a boolean `loop` local (CLJ-2641), dates before 1582 (CLJ-2849), `code-dispatch` (CLJ-2816, CLJ-2708), records and `containsValue` (CLJ-3011), `(quot Long/MIN_VALUE -1)` (CLJ-1254), lazy seqs read again after an exception (CLJ-1119, CLJ-2069), `require` in several threads (CLJ-1876, ask/9893).
- Small and by design or undocumented: a type hint for a functional interface converts at the start of a `loop` but not at `recur`; a direct-linked caller sees a redefinition only if it was never called before; a record with non-keyword extra keys prints in a form that can't be read; `exec` with `:err :pipe` can hang when nobody reads it (same family as bug 17).
- Classes made by `eval` are never unloaded once an instance has met a protocol method, a multimethod on classes or `print` (CLJ-1152, open since 2013); about 2.9 KB of heap and 3 classes each. 45 other ordinary operations don't grow (`repro/leaks.clj`).
- `seque` hides exceptions (CLJ-2404), unbounded multimethod cache (CLJ-2626: 100,001 entries), `dosync` clears the interrupt flag (CLJ-2909), `reset!` watches (CLJ-1770), `requiring-resolve` sees a load in progress (CLJ-2735), concurrent `with-redefs` (CLJ-1104), binding leak in pool threads (CLJ-2619).
- `clojure.reflect`'s `AsmReflector` (not the default) throws "NestMember requires ASM7" for every class with nested classes that was compiled for Java 11 or later, `String` and `ArrayList` among them; 1.12.6 throws for all classes of JDK 23 (CLJ-1323, closed as "Won't Fix"; ask/4274).
- `.stream`, `.spliterator` on a `subvec` of a `vector-of` vector: ClassCastException (CLJ-3005, reported on 2026-12-07). `(str (vector-of :int 1 2))` is "clojure.core.Vec@3e2" and not "[1 2]" (no ticket found; `pr-str` is right). Both from `repro/gvec_model.clj`.

### Not reproduced
- **`(:payload m)` returns nil although the map has the key** (ask/15073, a user's report on 1.12.4, Temurin JDK 25 with Shenandoah and virtual threads, ARM64, one to three times a week on ten machines). Once it starts on a machine it stays until the namespace is compiled again, while `(get m :payload)` and `(:payload m :NOT-FOUND)` are right.
  - By reading: `(:payload m)` goes through a call site (`KeywordInvokeExpr`, `Compiler.java:3808`; `KeywordLookupSite.java`) that keeps a small lookup object in a static field. Those objects are immutable with final fields, so no order of threads gives nil here. `Keyword.intern` and `Util.clearCache` look right too, and the reporter's checks speak against two keyword instances. A wrong JIT compilation is what I would suspect. I found no JDK bug that describes it.
  - Tried on the reporter's setting, Temurin 25.0.5.1 with Shenandoah on ARM64: `kw_callsite.clj`, 323 million calls on 40 call sites with six kinds of maps, 64 virtual threads, more than 7,000 collections: 0 wrong. `kw_churn.clj`, which makes new functions all the time so that each is compiled anew: 89,396 functions with Clojure 1.12.6 in four modes (default, generational, aggressive, C1 only), about 16,400 collections, 0 wrong. `kw_identity.clj` (JDK 21, Shenandoah in three modes, also ZGC and Serial), 590 to 750 million lookups each: never two instances of a keyword.
  - Outputs: `logs/final/keyword-callsite-jdk25.txt`.
  - determinismo would not settle it: on a Mac it can't interrupt compiled code between system calls, and on x86 the JIT compiler makes other code than on the reporter's ARM64.

## 4. Ruled out
Comparisons of the real functions with a simple model, with Java or with 1.12.6; nothing beyond the bugs above:

| What | Program in `repro/` | Checks |
|---|---|---|
| transducers against seq functions, 12 ways to run them | `xf_model.clj` | 480,000 |
| sorted collections, sets, relations, walk, zip, strings, seq functions | `misc_model.clj` | 2,780,000 |
| Java collection interfaces | `java_model.clj` | 911,216 |
| random programs, compiled against interpreted | `comp_model.clj` | over 100,000 programs |
| random interop programs, master against 1.12.6 | `diff_gen.sh` | 57,000 programs |
| `locking`, `try`, `loop`, closures: effects, and monitors free afterwards | `lock_model.clj` | 8,000 programs |
| dynamic bindings through futures, agents, `bound-fn`, `pmap`, delays | `binding_model.clj` | 304,000 programs |
| records against maps; print and read | `record_model.clj` | 2,660,000 |
| `drop` and friends, `stream-*` functions | `drop_model.clj` | 1,080,000 |
| spliterators and streams | `splits.clj` | 60,000 |
| numbers, `case`, destructuring, arities, method values, serialization, pprint | `num_`, `case_`, `destr_`, `arity_`, `ser_`, `pprint_model.clj`, `method_values.clj` | see the programs |
| agents with failures and restarts: order, once, await | `agent_fuzz.clj` | 1,650,555 actions |
| random nesting of 30 kinds of operations with locks | `nesting.clj` | 548,000 programs, 68,000 on virtual threads |
| `r/fold` inside delays inside `r/fold` | `fold_reentry.clj` | 243,216 |
| hierarchies, multimethod and protocol dispatch with changes between the calls | `dispatch_model.clj` | 1,609,000 |
| collections with colliding hashes, every older version checked again | `alias_fuzz.clj` | 81,000 runs |
| `drop`, `nthrest`, `partition` and others on 43 kinds of source | `seq_fuzz.clj` | 80,000 |
| stale dispatch after redefinitions, 3 reading threads | `cache_stale.clj` | 25 million redefinitions |
| zippers against editing by path; `clojure.math`, bit and unchecked functions, `parse-*` against Java | `zip_model.clj` | 560,000 |
| `for` and `doseq` with random modifiers | `for_model.clj` | 32,000 (two forms each) |
| `vector-of` against vectors (50 operations), `reduce-kv` on 14 kinds of maps, `data/diff` | `gvec_model.clj` | 56,400 |
| watches on atoms, vars, refs and agents: every change once, as one chain, while watches and validators come and go | `watch_chain.clj` | 594,000 changes |
| `clojure.string` on `StringBuilder` and `CharBuffer` against `String`, and against simple definitions; `iteration` | `string_model.clj` | 990,000 |
| `process/exec`, `start`, `shell/sh` from 4 threads: output complete, exit codes right | `exec_many.clj` | 1,680 |
| starvation of transactions without `ensure` | `starve.clj` | 2,595 groups, only bug 32 |

Also ruled out:
- `add-lib`/`sync-deps` blocked by a chatty CLI: `invoke-tool` reads stderr last, but the tool keeps its messages; 700 downloads wrote 0 bytes to stderr.
- `seque` repeating its last elements: 100,000 rounds, and the code drops the state at the end marker.
- Effects inside a `commute` function happen twice: the docstring says the function is applied twice.
- Taps blocked by a slow tap, `await` on failed agents, `iterate` with an impure function: documented.
- Parallel `eval` (`parallel_eval.clj`, 4 threads, 50,988 forms), `reducers/fold` (`fold_stress.clj`, 6,000 rounds), one prepl with output and taps from many threads (`prepl_load.clj`, 12,000 lines and 1,200 taps): nothing lost or wrong.
- `io/copy` cutting an emoji at the buffer boundary: the writer keeps the first half, 2,000 random texts came out right.
- `range` near the ends of `long`, 13 ways to use it, against BigInteger (`range_model.clj`): 165,000 checks.
- STM core on the real code: `stm_stress.clj`, 40 s, 4 threads: snapshots, counters, `ensure`, send count and send order all right.
- `:or` defaults that name sibling bindings: not supported, say the maintainers (ask/14478, CLJ-1613, ask/9746).
- Plain `require` in parallel fails only in the known way (CLJ-1876, ask/9893). Sessions of a stopped socket server go on; the docs don't promise otherwise.
- 939 namespaces of 116 libraries load the same on master and 1.12.6 except `reitit.ring` (section 3; `repro/libs/`). Clojure's own test suite passes on this build (`logs/final/suite-master.txt`: 825 tests, 26,089 assertions).

### Where client code can run while Clojure holds a lock or repeats a step
| Lock or loop | Can client code run inside? | Tested |
|---|---|---|
| `LockingTransaction` write locks at commit | commute functions, validators | bug 1 |
| `Ref` write lock (`trimHistory`, `getHistoryCount`) | no, but no owner check | bug 16 |
| `Var.bindRoot/alterRoot/commuteRoot`, monitor | update function, validator, watches | bugs 15 and 31 |
| `AReference.alterMeta/resetMeta/meta`, monitor | `alter-meta!` function | bug 31 |
| `ARef.addWatch/removeWatch`, monitor | no | no need |
| `Agent.restart`, monitor | validator; with a caller-runs executor the next action | by reading only |
| `Delay`, `LazySeq` locks | the body | bugs 3 and 4; no lock-order hang without a cyclic value |
| `MultiFn` read lock during lookup | `isa?`, the `:hierarchy` reference, `equals`/`hashCode` of dispatch values | bug 10. A lazy dispatch value that calls the same multimethod is realized before the lock is taken: no hang |
| `Compiler.MACRO_CHECK_LOCK` | loading of clojure.spec.alpha | by reading: that code is precompiled and expands no macro |
| `RT.doInit`, monitor | `user.clj` and the functions of `clojure.server.*` properties | by reading: another thread that calls `clojure.java.api.Clojure` waits until `user.clj` has ended |
| `RT/REQUIRE_LOCK` | loading a namespace | bug 11 |
| Static initializer of an ahead-of-time compiled namespace | all its top-level code | bug 35 |
| `io-prepl` lock | printing of the value, `print-method`, lazy seqs | bug 30 |
| socket server lock | no | bug 18 is about the order, not the lock |
| `IteratorSeq`, `EnumerationSeq`, monitors | the iterator | by reading: no second lock is taken |
| `DynamicClassLoader.loadClass`, monitor | no, it does not initialize classes | by reading |
| CAS loops: `Atom`, `Agent` queue, `Namespace`, `Keyword`, `MultiFn` | `swap!` function and validator may run again | documented |

## 5. The models
### Checks
TLC (tla2tools 1.8.0), breadth first, complete for the given bounds except where it says otherwise. `check.sh MODULE...` runs them, results in `logs/final/model-checks.txt`. For violated properties the numbers are those up to the first violation and depend on the number of workers. A pass says only that for these bounds, for interleavings at the modelled steps, with sequentially consistent memory. "tries" is the number of attempts per transaction, "hist" the ref history limit.

| Config | Bounds | Result | States generated / distinct |
|---|---|---|---|
| MC_core2 | 2 threads, 2 refs, deref, ensure, alter, send, 4 tries, hist 2 | pass | 50,149 / 27,543 |
| MC_core3r | 3 threads, 2 refs, opposite alters, commutes, sends, 2 tries, hist 1 | pass | 17,502,945 / 6,480,534 |
| MC_core3 | the same with 3 tries | **not complete**, stopped after 17 minutes: no violation in the first 70 levels | 129,620,436 / 49,077,042, 4.0 million states left |
| MC_mix3 | 3 threads, 2 refs, ensure with commute and alter, 3 tries, hist 1 | pass, depth 104 | 50,577,747 / 18,923,943 |
| MC_watch_tx, _abort, _throws | 2 threads, 3 refs, a watch that runs a transaction, aborts, throws | SendsExactlyOnce violated | 49,543 / 27,294 (first) |
| MC_watch_tx_fixed, MC_watch_nested_send | own send list per transaction | pass | 712,883 / 365,243; 62,400 / 33,819 |
| MC_commute, MC_commute_fixed | 2 threads, 2 refs | CommuteSnapshot violated; pass | 1,067 / 607; 7,153 / 3,926 |
| MC_delay, MC_delay_fixed | 2 threads, 2 refs, 1 delay | DelayNotPoisoned violated; pass | 358 / 218; 966 / 552 |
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

Assumptions: the 100 ms lock wait may time out at once; barging decided by age, its 10 ms wait by chance; a stopped transaction's mark on a ref counts as absent. Outside the models: Java memory model effects, interrupts, livelock (bug 33 was found on the real code), time.

Coverage of the brief: scenarios 1 to 6, 8 and 10 have configurations above; 7, 9 and 11 were tested directly on the code.

### Checked against recorded executions
**How.** `trace/instrument.py` copies `LockingTransaction.java` and `LazySeq.java` out of the clone and adds calls to a recorder (`trace/Trace.java`); the copies are compiled into `logs/work/` and put first on the classpath, the clone is not changed. Each step writes what it did and saw (value, version, commit point, identity of the seq) and a global clock before and after it. `trace/record_stm.clj` runs small random transactions (3 threads, 2 refs, 1 or 2 transactions of 1 to 4 operations each: deref, alter, commute, ensure, send), `trace/record_lazy.clj` lets 3 threads read an outer lazy seq whose body returns an inner one, with and without exceptions. `models/stm_trace.tla` and `models/lazy_trace.tla` then ask TLC whether the model can take exactly these steps with these values, each at some moment inside its interval.

**Result for `lazyseq.tla`: accepted as it was**: all 5,000 of 5,000 recorded executions (91,565 steps; 5 seeds, with 0 to 40% of the bodies throwing).

**Result for `stm.tla`: accepted**, all 6,000 of 6,000 recorded executions (458,699 steps, 10 seeds, `logs/final/trace-validation.txt`). The first version, written only by reading the code, was not accepted; the recordings showed six things that reading had missed, and the model now has them:
1. `(ensure r)` is an ensure and then a deref (`Ref.touch`, then `deref`), two steps that can fail separately. 
2. At commit the altered refs are locked in the order of a `HashSet` of identity hashes. 
3. A failing transaction decides to fail, then gives its locks back, then marks itself stopped (or, in `blockAndBail`, the other way round). So two transactions can stop each other. **This led to bugs 32 and 33.**
4. `lock()` gives the write lock back at once when it bails, before the transaction is stopped.
5. `alter` checks again whether the transaction was stopped between its read and its write.
6. `deref`, `ensure` and `commute` check that the transaction still runs *before* they wait for the ref's read lock. So a transaction that is stopped by another one while it waits still finishes that operation.

To see that the check can say no, one observation in a recording was changed (`trace/mutate.py`): 400 of 400 (STM) and 499 of 500 (lazy seq) were rejected; the one accepted had only the identity of an object changed that nobody reads again. A copy of the code without the check for a newer version in `lock()` was noticed too: 80 of 500 executions rejected.

**What this does not show.** That the model allows what was recorded, not that the code can do everything the model does, or that the code does only what the model allows. Watches, validators, delays, sends that are dispatched, history above 10 and interrupts were not recorded. The recorder adds a memory barrier to every step.

## 6. Other JVMs and garbage collectors
`repro/jvms.sh`, result in `logs/final/other-jvms.txt`. Each race was run with G1, ZGC, Parallel GC, only C1, only C2 (JDK 23) and Shenandoah (JDK 21; this JDK 23 has none), always with 4 processors. The numbers are failures in one run.

| Bug | G1 | ZGC | Parallel | C1 only | C2 only | Shenandoah |
|---|---|---|---|---|---|---|
| 5 range (three kinds) | 2, 2, 0 | 29, 3, 18 | 24, 20, 1 | 7, 0, 1 | 1, 4, 3 | 19, 1, 2 |
| 9 extend | 17 | 19 | 16 | 7 | 20 | 48 |
| 10 multimethod (guest seen by admin) | 285 | 671 | 121 | 397 | 325 | 727 |
| 3 delay | 2,364 | 2,773 | 3,655 | 1,048 | 3,094 | 3,037 |
| 4 lazy seq in a transaction | 247 | 169 | 155 | 10 | 834 | 231 |
| 34 pprint, of 200 | 194 | 197 | 195 | 200 | 194 | 192 |
| 36 proxy-super, calls (of 40,000) that still ran the proxy's code | 64 | 160 | 39 | 25 | 244 | 337 |
| 32 commute, of 3 waiting times | 3 | 3 | 3 | 3 | 2 | 3 |
| shared lazy seqs, wrong ones of 105,000 to 177,000 | 0 | 0 | 0 | 0 | 0 | 0 |

So none of them depends on the collector or on one compiler. The shared lazy seqs (where the new code has fields that are not volatile) were also run with C2's random scheduling options (`StressLCM`, `StressGCM`, `StressIGVN`, `StressCCP`): never wrong. All of this is ARM; x86 was not tried.

On JDK 25.0.5.1, master, these gave the same as on JDK 23: `method_values.clj`, `comp_model.clj`, `misc_model.clj`, `lock_model.clj`, `zip_model.clj`, `nesting.clj`.

## 7. Open
- Outside the models and the recordings: watches, validators and delays inside recorded transactions, histories above 10, weak-memory effects. Interrupts were only tested on the real code (`interrupts.clj`: 36,431 rounds with 2 million interrupts, everything usable and right afterwards).
- MC_core3 with 3 tries per transaction was not finished (section 5).
- Everything ran on ARM; x86 was not tried.
- ask/15073 (section 3) stays unexplained.
- How often the rare triggers occur in practice is my judgement, not measured, except bug 24 (2,096 local jars searched) and the `:or` change (116 libraries loaded).
- "New" depends on the search; bugs 32, 1, 23, 45 and 44 are the ones I would check with the maintainers first.

## 8. Files
`modeling-brief.md`, `progress.md` (what happened when), `models/` (specs and configurations; `gen_stm.py` writes those of `stm.tla`), `check.sh` (runs configurations), `trace/` (recorder and trace validation: `build.sh`, then `stm.sh` and `lazy.sh`), `repro/` (reproductions, comparisons, `all.sh`), `logs/final/` (outputs cited here).
