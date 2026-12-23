# Modeling brief: Clojure's stateful machinery (master fa861c4e, 2026-12-04)

## 1. Overview
- Target: `src/jvm/clojure/lang` and `src/clj/clojure/core*.clj`, Clojure 1.13.0-master-SNAPSHOT, no local changes. **Category B** (shared memory, locks, CAS, ownership hand-over).
- STM: multi-version refs with global points (`lastPoint`), per-ref read/write locks, write intent in `tinfo`, barging by age, commit under all write locks. Agents: a CAS queue per agent, one action at a time, sends held in a transaction's `actions` list or a thread-local `nested` vector.

### Is each part really used and maintained?
| Focus | Public or on an ordinary path | Recent care by the maintainers | Verdict |
|---|---|---|---|
| STM + sends held until commit | `dosync`, `ref`, `alter`, `commute`, `ensure`, `send`; `require` itself runs a transaction (core.clj:6088, 6190), so does every `clojure.test` assertion counter (test.clj:322) | CLJ-1798 merged and released in 1.12.2 (Aug 2025); documented reference pages, not deprecated | in |
| Agents and executors | `send`, `send-off`, `send-via`, `await`; `future` and `pmap` share the pool | docstrings changed 2026-12-03 (CLJ-2476) | in |
| `delay`, `lazy-seq`, `range` | everywhere | locks replaced in 1.12.0 (CLJ-2804), visibility fix in 1.12.4 (CLJ-2924), Range 2022 (CLJ-2721), LongRange race fixed (CLJ-1914) | in |
| Protocol extension | `extend`, `extend-type`, `extend-protocol` | core_deftype.clj changed 2026-09-23 | in |
| Multimethod caches | `defmulti` | 2021 (CLJ-2234) | in, lower priority |
| Transients, `merge`, `merge-with`, `select-keys`, `into` | everywhere | rewritten for 1.13 (CLJ-2980, 2982, 2986, 1789) | in, by differential test |
| Socket server | `clojure.core.server`, used by editors | CLJ-2897 (2025-08) | in, small |
| `seque` | public, less used | open tickets since 2018, CLJ-2885 (2024) | first only a probe; one new hang found from the code |

Focus chosen first: where two of these mechanisms meet (transaction inside a watch, delay forced in a transaction, agent on a user's executor), because each one alone is old and well used, and the tests in `test/clojure/test_clojure/{refs,agents,delays}.clj` never combine them.

## 2. Scenarios
1. **Post-commit work shares state with the next transaction** (High). `LockingTransaction.run` keeps held sends in the field `actions` (LockingTransaction.java:106). After commit it calls watches (371-374) and only then dispatches (375-378). A `dosync` inside a watch finds the thread's transaction object with `info == null` and re-enters `t.run(fn)` on the same object (234-238). The inner run's `finally` clears `actions` on every retry or abort (381-385). A watch that throws skips the dispatch loop.
2. **STM core** (High, baseline). Snapshot reads, first-committer-wins, `ensure`, `commute`, barging, history and faults. `doCommute` reads the newest value, not the one at the read point (467-483).
3. **Run-once caches fed by an exception that means "try again"** (High). `Delay.realize` stores any Throwable for good (Delay.java:42-50); `RetryEx` is a Throwable that only means "restart".
4. **Two-field lazy publication** (High). `Range.forceChunk` tests `_chunk` and writes `_chunk` before `_chunkNext` (Range.java:98-136); `LongRange` had the same order, fixed by CLJ-1914 in 2016.
5. **Lost update between an atomic var change and a derived rebuild** (Medium). `extend` = `alter-var-root` then `-reset-methods` with the value that this thread's `alter-var-root` returned (core_deftype.clj:847, 643-646).
6. **Agent hand-over to an executor** (High). `Action.execute` swallows a rejection (Agent.java:87-103) after the action is already at the head of the queue (258-269).
7. **Registry clean-up by name** (Low). `start-server`'s accept thread removes `name` from `servers` when it ends, whoever owns the name by then (server.clj, `start-server`/`stop-server`).
8. **Client code under the write locks at commit** (High; added 15:31 after the first round, which had assumed that commute functions only touch their own ref). `LockingTransaction.run` calls commute functions (300) and validators (313) while it holds the refs' write locks; a deref in them waits for another ref's read lock without a limit (doGet 404), while the locks themselves are only tried for 100 ms.
9. **Client code under other internal locks** (Medium; added). Var monitor during `alter-var-root` and its watches (Var.java:309-317), `RT.REQUIRE_LOCK` during a load (core.clj:6357), agent-held sends in `seque` (core.clj:5708).
10. **Two separate reads of a cache and its key** (Medium; added). `MultiFn.getMethod` checks `cachedHierarchy` and then reads `methodCache` (MultiFn.java:142-150).
11. **Regressions in 1.13** (added). Fresh commits compared with 1.12.6 by differential tests.

## 3. Modeling recommendations
- Model: scenarios 1-3 in one STM model (`stm.tla`), 4 in `range.tla`, 5 in `extend.tla`, 6 in `agent.tla` together with error modes, `restart-agent` and queues.
- Later additions: 8 in `commit_locks.tla`, the lazy seq protocol in `lazyseq.tla`, 10 in `multifn.tla`; 9 and 11 are deterministic or timing-free and were tested directly.
- Do not model: 7 (two lines, tested directly), collections (differential test), Java memory model effects below volatile/lock (TLC's interleavings are sequentially consistent; noted as a limit), `ensure` livelock (known, CLJ-2301).
- Fault model: preemption between any two shared accesses; a lock wait that times out; a watch, action or validator that throws; an executor that rejects.
- Assumptions taken from the docs: transaction bodies have no side effects; `commute` functions commute; one thread runs one transaction.

## 5. Properties
| Property | Kind | Source |
|---|---|---|
| SendsExactlyOnce: a send of a committed transaction is dispatched once, of an aborted one never | safety | clojure.org/reference/agents: "any dispatches made in a transaction are held until it commits, and are discarded if it is retried or aborted" |
| SnapshotReads: every `deref` in a transaction returns the newest version at or before its read point | safety | clojure.org/reference/refs: "All reads of Refs will see a consistent snapshot" |
| CommuteSnapshot: the same for the in-transaction value `commute` returns | safety | same, and the docstring of `commute` ("in-transaction-value") |
| FirstCommitterWins, EnsureHolds: at the commit point nobody has committed a newer version of a ref that was set or ensured | safety | docstrings of `alter`, `ensure` |
| NoLostIncrement: final value = number of committed increments | safety | `alter`, `commute` |
| DelayNotPoisoned: a delay never holds the STM's own restart signal | safety | docstring of `delay` |
| NoTruncation: every reader of a range sees all of it | safety | docstring of `range`; CLJ-1914 |
| ExtensionsUsable: once all `extend` calls returned, every method knows every extension | safety | docstring of `extend` |
| AgentNotStuck: a queue that is not empty, on an agent that has not failed, has a runner | safety | docstrings of `send`, `await` |
| NoWaitCycle: no set of transactions waits for each other without a limit | safety (a deadlock state) | clojure.org/reference/refs: "Readers and commuters will never block writers, commuters, or other readers. Writers will never block commuters, or readers." |
| BodyOnce, StableValue, NoSilentEmpty, OneIteration (lazy seqs) | safety | docstring of `lazy-seq` |
| RightMethod: a call uses the caller's hierarchy | safety | docstring of `defmulti` |
| ActionsInOrderOnce | safety | clojure.org/reference/agents |

## 6. Defect ledger
See `report.md`; each candidate has its status there (MC = model, CR = code review, DT = differential test).
