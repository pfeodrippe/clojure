-------------------------------- MODULE stm --------------------------------
(* clojure.lang.LockingTransaction / Ref / held agent sends / Delay forced   *)
(* inside a transaction. Line numbers: LockingTransaction.java at fa861c4e.  *)
(* One action per step that another thread can observe. A thread's program   *)
(* is a sequence of operations; a ref may have a watch, which is itself a    *)
(* program run in a nested dosync, or a watch that throws.                   *)
EXTENDS Naturals, Integers, Sequences, FiniteSets, TLC

CONSTANTS Threads, Refs, Prog, Watch, MaxTries, MaxHist, FixActions, FixDelay, FixCommute

None == 0   \* threads are 1..n
VARIABLES
  lastPoint,  \* global AtomicLong (74)
  hist,       \* ref -> <<newest, ..., oldest>> of [val, pt]  (Ref.tvals ring)
  faults,     \* ref -> BOOLEAN  (faults.get() > 0)
  wlock,      \* ref -> thread | None
  rlock,      \* ref -> set of threads (only ensure keeps a read lock)
  tinfo,      \* ref -> thread whose *running* info is there | None (a stopped info behaves as null)
  delay,      \* "unforced" | "value" | "poisoned"
  th,         \* thread -> local state and the LockingTransaction object's fields
  log,        \* ghost: ref -> set of committed points
  incs,       \* ghost: ref -> number of committed increments
  committed,  \* ghost: set of send ids whose transaction committed
  disp,       \* ghost: send id -> number of times handed to its agent
  bad         \* ghost: set of violated commit-time conditions

vars == <<lastPoint, hist, faults, wlock, rlock, tinfo, delay, th, log, incs, committed, disp, bad>>
shared == <<lastPoint, hist, faults, wlock, rlock, tinfo, delay>>
ghosts == <<log, incs, committed, disp, bad>>

Prefix(s) == s
OpsOf(p) == {p[i] : i \in 1..Len(p)}
SendIds == {<<t, d, i>> : t \in Threads, d \in 0..1, i \in 1..8}

EmptyTx == [vals |-> <<>>, sets |-> {}, comm |-> <<>>, ens |-> {}, locked |-> {}, ensGhost |-> {}, reads |-> {}, creads |-> {}, own |-> {}]

InitTh == [pc |-> "begin", ip |-> 1, depth |-> 0, status |-> "STOPPED", rp |-> 0, sp |-> 0, tries |-> 0,
           tx |-> EmptyTx, acts |-> <<>>, notify |-> {}, saved |-> {}, todo |-> {}, cp |-> 0, code |-> <<>>, wasEns |-> FALSE,
           thrown |-> FALSE,
           late |-> FALSE]   \* passed an operation's running() check, then was stopped by another transaction

Init ==
  /\ lastPoint = 0
  /\ hist = [r \in Refs |-> <<[val |-> 0, pt |-> 0]>>]
  /\ faults = [r \in Refs |-> FALSE]
  /\ wlock = [r \in Refs |-> None]
  /\ rlock = [r \in Refs |-> {}]
  /\ tinfo = [r \in Refs |-> None]
  /\ delay = "unforced"
  /\ th = [t \in Threads |-> [InitTh EXCEPT !.code = Prog[t]]]
  /\ log = [r \in Refs |-> {0}]
  /\ incs = [r \in Refs |-> 0]
  /\ committed = {}
  /\ disp = [s \in SendIds |-> 0]
  /\ bad = {}

Dom(f) == DOMAIN f
Put(f, k, v) == [x \in (DOMAIN f) \cup {k} |-> IF x = k THEN v ELSE f[x]]
Running(t) == th[t].status \in {"RUNNING", "COMMITTING"}         \* Info.running (57-60)
Newest(r) == hist[r][1]
ReadAt(r, p) == {i \in 1..Len(hist[r]) : hist[r][i].pt <= p}      \* doGet's walk (407-412)
MinOf(S) == CHOOSE x \in S : \A y \in S : x <= y
Op(t) == th[t].code[th[t].ip]
AtOp(t, k) == th[t].pc = "body" /\ th[t].ip <= Len(th[t].code) /\ Op(t).k = k
Unowned(t) == [r \in Refs |-> IF tinfo[r] = t THEN None ELSE tinfo[r]]
Next1(s, t) == [s EXCEPT !.ip = @ + 1, !.pc = "body", !.late = FALSE]
Checked(t) == Running(t) \/ th[t].late

(* run(): start of an attempt (262-273) *)
Begin(t) ==
  /\ th[t].pc = "begin"
  /\ lastPoint' = lastPoint + 1
  /\ th' = [th EXCEPT ![t] = [@ EXCEPT !.pc = "body", !.ip = 1, !.status = "RUNNING", !.rp = lastPoint + 1,
                                       !.sp = IF th[t].tries = 0 THEN lastPoint + 1 ELSE @, !.tx = EmptyTx]]
  /\ UNCHANGED <<hist, faults, wlock, rlock, tinfo, delay, ghosts>>

(* retryex reaches run()'s catch and finally with done = false (350-386):
   unlock, release ensures, stop(RETRY), actions.clear() *)
RetryState(t) == [th[t] EXCEPT !.pc = IF th[t].tries + 1 < MaxTries THEN "begin" ELSE "gaveup",
                               !.tries = @ + 1, !.status = "STOPPED", !.tx = EmptyTx, !.late = FALSE,
                               !.acts = IF FixActions THEN SelectSeq(@, LAMBDA a : a \notin th[t].tx.own) ELSE <<>>]
Unlock(t) == /\ wlock' = [r \in Refs |-> IF wlock[r] = t THEN None ELSE wlock[r]]
             /\ rlock' = [r \in Refs |-> rlock[r] \ {t}]
             /\ tinfo' = Unowned(t)
Retry(t) == /\ th' = [th EXCEPT ![t].pc = "failing"]        \* the decision; locks and Info stay visible until RetryStop
            /\ UNCHANGED <<wlock, rlock, tinfo>>             \* (as one step, two transactions could never stop each other)
\* after the decision the locks are released and the Info is stopped, in this order (run's finally, 358-366)
\* or, in blockAndBail, first stopped and (up to 100 ms later) released
Rest(t) == UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>
Unlocks(t) == wlock' = [r \in Refs |-> IF wlock[r] = t THEN None ELSE wlock[r]] /\ rlock' = [r \in Refs |-> rlock[r] \ {t}]
RelFirst(t)  == th[t].pc = "failing" /\ th' = [th EXCEPT ![t].pc = "released"] /\ Unlocks(t) /\ UNCHANGED tinfo /\ Rest(t)
StopFirst(t) == th[t].pc = "failing" /\ th' = [th EXCEPT ![t].pc = "stopped", ![t].status = "STOPPED"] /\ tinfo' = Unowned(t) /\ UNCHANGED <<wlock, rlock>> /\ Rest(t)
RetryStop(t) == /\ th[t].pc \in {"released", "stopped"} /\ th' = [th EXCEPT ![t] = RetryState(t)] /\ Unlock(t) /\ Rest(t)
SetNotRunning(t) == /\ th[t].pc \in {"setLock", "setPut"} /\ ~Running(t) /\ Retry(t)    \* doSet's own check (425)
                    /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>

(* every operation starts with if(!info.running()) throw retryex *)
NotRunning(t) ==
  /\ th[t].pc = "body" /\ th[t].ip <= Len(th[t].code) /\ Op(t).k \in {"deref", "alter", "commute", "ensure", "force"}
  /\ ~Running(t) /\ ~th[t].late
  /\ Retry(t)
  /\ delay' = IF Op(t).k = "force" /\ delay = "unforced" /\ ~FixDelay THEN "poisoned" ELSE delay
  /\ UNCHANGED <<lastPoint, hist, faults, ghosts>>

(* doGet (397-422) *)
GetBody(t, r, ok(_), fail) ==
  IF r \in Dom(th[t].tx.vals) THEN ok([val |-> th[t].tx.vals[r], pt |-> -1])
  ELSE /\ wlock[r] \in {None, t}
       /\ LET c == ReadAt(r, th[t].rp) IN
          IF c # {} THEN ok(hist[r][MinOf(c)]) ELSE fail

Deref(t) ==
  /\ AtOp(t, "deref") /\ Checked(t)
  /\ LET r == Op(t).r
         ok(v) == /\ th' = [th EXCEPT ![t] = [Next1(@, t) EXCEPT !.tx.reads = IF v.pt = -1 THEN @ ELSE @ \cup {<<r, v.pt>>}]]
                  /\ UNCHANGED <<shared, ghosts>>
         fail  == /\ faults' = [faults EXCEPT ![r] = TRUE] /\ Retry(t)
                  /\ UNCHANGED <<lastPoint, hist, delay, ghosts>>
     IN GetBody(t, r, ok, fail)

(* (force d) where d = (delay @r): Delay.realize keeps any Throwable (Delay.java:42-50) *)
Force(t) ==
  /\ AtOp(t, "force") /\ Checked(t)
  /\ LET r == Op(t).r
         ok(v) == /\ th' = [th EXCEPT ![t] = Next1(@, t)] /\ delay' = "value"
                  /\ UNCHANGED <<lastPoint, hist, faults, wlock, rlock, tinfo, ghosts>>
         fail  == /\ faults' = [faults EXCEPT ![r] = TRUE] /\ Retry(t)
                  /\ delay' = IF FixDelay THEN delay ELSE "poisoned"
                  /\ UNCHANGED <<lastPoint, hist, ghosts>>
     IN CASE delay = "value"    -> th' = [th EXCEPT ![t] = Next1(@, t)] /\ UNCHANGED <<shared, ghosts>>
          [] delay = "poisoned" -> Retry(t) /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>
          [] OTHER              -> GetBody(t, r, ok, fail)

(* alter = doGet, then doSet (424-436) -> lock (127-159). A guarded alter ("alterIf0") acts only
   if another ref still reads 0: the write-skew shape that ensure is for. *)
AlterGet(t) ==
  /\ AtOp(t, "alter") /\ Checked(t)
  /\ LET r == Op(t).r
         ok(v) == /\ th' = [th EXCEPT ![t] = [@ EXCEPT !.pc = IF r \in th[t].tx.sets THEN "setPut" ELSE "setLock", !.late = FALSE,
                                                       !.tx.reads = IF v.pt = -1 THEN @ ELSE @ \cup {<<r, v.pt>>},
                                                       !.cp = v.val,
                                                       !.tx.ens = IF r \in th[t].tx.sets THEN @ ELSE @ \ {r}]]
                  /\ rlock' = IF r \in th[t].tx.sets THEN rlock ELSE [rlock EXCEPT ![r] = @ \ {t}]   \* releaseIfEnsured (129)
                  /\ UNCHANGED <<lastPoint, hist, faults, wlock, tinfo, delay, ghosts>>
         fail  == /\ faults' = [faults EXCEPT ![r] = TRUE] /\ Retry(t)
                  /\ UNCHANGED <<lastPoint, hist, delay, ghosts>>
     IN GetBody(t, r, ok, fail)
SetPut(t) ==
  /\ th[t].pc = "setPut"
  /\ LET r == Op(t).r IN th' = [th EXCEPT ![t] = [Next1(@, t) EXCEPT !.tx.vals = Put(@, r, th[t].cp + 1), !.cp = 0]]
  /\ UNCHANGED <<shared, ghosts>>
Free(r) == wlock[r] = None /\ rlock[r] = {}
SetLock(t) ==       \* tryWriteLock (134) and the checks under it (137-142)
  /\ th[t].pc = "setLock"
  /\ LET r == Op(t).r IN
     IF ~Free(r) THEN Retry(t) /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>        \* 100 ms passed
     ELSE IF Newest(r).pt > th[t].rp THEN Retry(t) /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>
     ELSE /\ wlock' = [wlock EXCEPT ![r] = t]
          /\ th' = [th EXCEPT ![t].pc = IF tinfo[r] \notin {None, t} THEN "setBarge" ELSE "setInstall"]
          /\ UNCHANGED <<lastPoint, hist, faults, rlock, tinfo, delay, ghosts>>
(* An operation checks running() and only then waits for the ref's read lock (397-404, 438-443, 467-476): a transaction
   that is stopped in between still finishes this operation *)
MayBeLate(o) == IF th[o].pc = "body" /\ th[o].ip <= Len(th[o].code) /\ Op(o).k \in {"deref", "alter", "commute", "ensure", "force"} THEN BOOLEAN ELSE {FALSE}
Kill(o, t2, b) == [t2 EXCEPT ![o].status = "KILLED", ![o].late = b]
SetBarge(t) ==      \* barge (192-203) or blockAndBail (161-173)
  /\ th[t].pc = "setBarge"
  /\ LET r == Op(t).r  o == tinfo[r] IN
     \/ /\ o \notin {None, t} /\ th[t].sp < th[o].sp /\ th[o].status = "RUNNING"     \* bargeTimeElapsed: either way
        /\ \E b \in MayBeLate(o) : th' = [Kill(o, th, b) EXCEPT ![t].pc = "setInstall"]
        /\ tinfo' = Unowned(o)
        /\ UNCHANGED <<lastPoint, hist, faults, wlock, rlock, delay, ghosts>>
     \/ /\ th' = [th EXCEPT ![t].pc = "failing"] /\ wlock' = [wlock EXCEPT ![r] = None]      \* lock() gives this one back at once (149)
        /\ UNCHANGED <<rlock, tinfo>> /\ Rest(t)
SetInstall(t) ==    \* ref.tinfo = info; unlock (151-158); vals.put (434)
  /\ th[t].pc = "setInstall"
  /\ LET r == Op(t).r IN
     /\ tinfo' = [tinfo EXCEPT ![r] = IF Running(t) THEN t ELSE None]
     /\ wlock' = [wlock EXCEPT ![r] = None]
     /\ th' = [th EXCEPT ![t] = [Next1(@, t) EXCEPT !.tx.vals = Put(@, r, th[t].cp + 1), !.tx.sets = @ \cup {r}, !.cp = 0]]
  /\ UNCHANGED <<lastPoint, hist, faults, rlock, delay, ghosts>>

(* doCommute (467-491): first use reads the newest value, whatever the read point *)
Commute(t) ==
  /\ AtOp(t, "commute") /\ Checked(t)
  /\ LET r == Op(t).r
         inTx == r \in Dom(th[t].tx.vals)
         c == ReadAt(r, th[t].rp) IN
     /\ inTx \/ wlock[r] \in {None, t}
     /\ IF FixCommute /\ ~inTx /\ c = {}      \* not in the code: what a snapshot read would do
        THEN Retry(t) /\ faults' = [faults EXCEPT ![r] = TRUE] /\ UNCHANGED <<lastPoint, hist, delay, ghosts>>
        ELSE LET v == IF inTx THEN [val |-> th[t].tx.vals[r], pt |-> -1]
                      ELSE IF FixCommute THEN hist[r][MinOf(c)] ELSE Newest(r) IN
             /\ th' = [th EXCEPT ![t] = [Next1(@, t) EXCEPT !.tx.vals = Put(@, r, v.val + 1),
                                   !.tx.comm = Put(@, r, (IF r \in Dom(@) THEN @[r] ELSE 0) + 1),
                                   !.tx.creads = IF v.pt = -1 THEN @ ELSE @ \cup {<<r, v.pt>>}]]
             /\ UNCHANGED <<shared, ghosts>>

(* doEnsure (438-465) *)
Ensure(t) ==
  /\ AtOp(t, "ensure") /\ Checked(t)
  /\ LET r == Op(t).r IN
     IF r \in th[t].tx.ens THEN th' = [th EXCEPT ![t] = Next1(@, t)] /\ UNCHANGED <<shared, ghosts>>
     ELSE /\ wlock[r] \in {None, t}
          /\ IF Newest(r).pt > th[t].rp \/ tinfo[r] \notin {None, t}
             THEN Retry(t) /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>
             ELSE /\ th' = [th EXCEPT ![t] = [Next1(@, t) EXCEPT !.tx.ens = IF tinfo[r] = t THEN @ ELSE @ \cup {r},
                                                                 !.tx.ensGhost = @ \cup {r}]]
                  /\ rlock' = IF tinfo[r] = t THEN rlock ELSE [rlock EXCEPT ![r] = @ \cup {t}]
                  /\ UNCHANGED <<lastPoint, hist, faults, wlock, tinfo, delay, ghosts>>

Send(t) ==          \* Agent.dispatchAction (246-249) -> enqueue (393)
  /\ AtOp(t, "send")
  /\ LET s == <<t, th[t].depth, th[t].ip>> IN
     th' = [th EXCEPT ![t] = [Next1(@, t) EXCEPT !.acts = Append(@, s), !.tx.own = @ \cup {s}]]
  /\ UNCHANGED <<shared, ghosts>>

(* the body throws an ordinary exception: finally with done = false, no retry.
   At depth 1 the watch function catches it. *)
Throw(t) ==
  /\ AtOp(t, "throw")
  /\ th' = [th EXCEPT ![t] = [RetryState(t) EXCEPT !.pc = IF th[t].depth = 1 THEN "notify" ELSE "aborted", !.depth = 0,
                                                    !.notify = th[t].saved, !.tries = 0]]
  /\ Unlock(t)
  /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>

(* commit *)
CommitCAS(t) ==     \* 275
  /\ th[t].pc = "body" /\ th[t].ip > Len(th[t].code)
  /\ IF th[t].status = "RUNNING"
     THEN /\ th' = [th EXCEPT ![t].status = "COMMITTING", ![t].pc = "cmtCommute", ![t].todo = Dom(th[t].tx.comm) \ th[t].tx.sets]
          /\ UNCHANGED <<shared, ghosts>>
     ELSE Retry(t) /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>
CmtRelease(t) ==    \* 277-284, commutes is a TreeMap: ascending ref id
  /\ th[t].pc = "cmtCommute"
  /\ IF th[t].todo = {} THEN /\ th' = [th EXCEPT ![t].pc = "cmtSets", ![t].todo = th[t].tx.sets] /\ UNCHANGED <<shared, ghosts>>
     ELSE LET r == MinOf(th[t].todo) IN
          /\ th' = [th EXCEPT ![t].pc = "cmtLock", ![t].wasEns = r \in th[t].tx.ens, ![t].tx.ens = @ \ {r}]
          /\ rlock' = [rlock EXCEPT ![r] = @ \ {t}]
          /\ UNCHANGED <<lastPoint, hist, faults, wlock, tinfo, delay, ghosts>>
CmtLock(t) ==       \* 285-301
  /\ th[t].pc = "cmtLock"
  /\ LET r == MinOf(th[t].todo)  o == tinfo[r]
         take(th2) == /\ wlock' = [wlock EXCEPT ![r] = t]
                      /\ th' = [th2 EXCEPT ![t] = [@ EXCEPT !.pc = "cmtCommute", !.todo = @ \ {r}, !.tx.locked = @ \cup {r},
                                                            !.tx.vals = Put(@, r, Newest(r).val + th[t].tx.comm[r])]]
     IN IF ~Free(r) \/ (th[t].wasEns /\ Newest(r).pt > th[t].rp)
        THEN Retry(t) /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>
        ELSE IF o \notin {None, t}
        THEN \/ /\ th[t].sp < th[o].sp /\ th[o].status = "RUNNING"
                /\ (\E b \in MayBeLate(o) : take(Kill(o, th, b))) /\ tinfo' = Unowned(o)
                /\ UNCHANGED <<lastPoint, hist, faults, rlock, delay, ghosts>>
             \/ /\ Retry(t) /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>
        ELSE take(th) /\ UNCHANGED <<lastPoint, hist, faults, rlock, tinfo, delay, ghosts>>
CmtSets(t) ==       \* 303-307
  /\ th[t].pc = "cmtSets"
  /\ IF th[t].todo = {} THEN th' = [th EXCEPT ![t].pc = "cmtPoint"] /\ UNCHANGED <<shared, ghosts>>
     ELSE \E r \in th[t].todo :     \* sets is a HashSet of refs with identity hashes: any order
          IF Free(r) THEN /\ wlock' = [wlock EXCEPT ![r] = t]
                          /\ th' = [th EXCEPT ![t].todo = @ \ {r}, ![t].tx.locked = @ \cup {r}]
                          /\ UNCHANGED <<lastPoint, hist, faults, rlock, tinfo, delay, ghosts>>
          ELSE Retry(t) /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>
CmtPoint(t) ==      \* 318
  /\ th[t].pc = "cmtPoint"
  /\ lastPoint' = lastPoint + 1
  /\ th' = [th EXCEPT ![t].pc = "cmtWrite", ![t].cp = lastPoint + 1, ![t].todo = Dom(th[t].tx.vals)]
  /\ bad' = bad \cup (IF \E r \in th[t].tx.sets : Newest(r).pt > th[t].rp THEN {"set-overwrites-newer"} ELSE {})
                \cup (IF \E r \in th[t].tx.ensGhost : Newest(r).pt > th[t].rp THEN {"ensure-broken"} ELSE {})
  /\ UNCHANGED <<hist, faults, wlock, rlock, tinfo, delay, log, incs, committed, disp>>
CmtWrite(t) ==      \* 319-344, one ref at a time under its write lock
  /\ th[t].pc = "cmtWrite"
  /\ IF th[t].todo = {}
     THEN /\ th' = [th EXCEPT ![t].pc = "finally", ![t].status = "COMMITTED"]
          /\ committed' = committed \cup th[t].tx.own
          /\ incs' = [r \in Refs |-> incs[r] + Cardinality({i \in 1..Len(th[t].code) : th[t].code[i].k \in {"alter", "commute"} /\ th[t].code[i].r = r})]
          /\ UNCHANGED <<shared, log, disp, bad>>
     ELSE \E r \in th[t].todo :
          LET nv == [val |-> th[t].tx.vals[r], pt |-> th[t].cp]  n == Len(hist[r]) - 1 IN
          /\ hist' = [hist EXCEPT ![r] = IF faults[r] /\ n < MaxHist THEN <<nv>> \o @ ELSE <<nv>> \o SubSeq(@, 1, Len(@) - 1)]
          /\ faults' = [faults EXCEPT ![r] = IF n < MaxHist THEN FALSE ELSE @]
          /\ log' = [log EXCEPT ![r] = @ \cup {th[t].cp}]
          /\ th' = [th EXCEPT ![t].todo = @ \ {r}]
          /\ UNCHANGED <<lastPoint, wlock, rlock, tinfo, delay, incs, committed, disp, bad>>
Finally(t) ==       \* 356-366
  /\ th[t].pc = "finally"
  /\ Unlock(t)
  /\ th' = [th EXCEPT ![t].pc = "notify", ![t].status = "STOPPED", ![t].cp = 0, ![t].tries = 0,
                      ![t].notify = {r \in Dom(th[t].tx.vals) : Watch[r] # <<>>}, ![t].tx = EmptyTx]
  /\ UNCHANGED <<lastPoint, hist, faults, delay, ghosts>>

(* watches run after stop(): info == null but the same object (371-374; 233-238) *)
Notify(t) ==
  /\ th[t].pc = "notify"
  /\ IF th[t].notify = {} THEN th' = [th EXCEPT ![t].pc = "dispatch"]
     ELSE LET r == MinOf(th[t].notify) IN
          IF Watch[r][1].k = "watch-throws"
          THEN th' = [th EXCEPT ![t] = [@ EXCEPT !.pc = "done", !.thrown = TRUE, !.acts = <<>>, !.notify = {}]]   \* 381-385
          ELSE th' = [th EXCEPT ![t] = [@ EXCEPT !.pc = "begin", !.depth = 1, !.tries = 0, !.code = Watch[r],
                                                 !.saved = th[t].notify \ {r}, !.notify = {}]]
  /\ UNCHANGED <<shared, ghosts>>
Dispatch(t) ==      \* 375-384
  /\ th[t].pc = "dispatch"
  /\ LET a == th[t].acts IN disp' = [s \in SendIds |-> disp[s] + Cardinality({i \in 1..Len(a) : a[i] = s})]
  /\ th' = [th EXCEPT ![t] = [@ EXCEPT !.acts = <<>>, !.pc = IF th[t].depth = 1 THEN "notify" ELSE "done",
                                       !.depth = 0, !.notify = IF th[t].depth = 1 THEN th[t].saved ELSE {}, !.saved = {}]]
  /\ UNCHANGED <<shared, log, incs, committed, bad>>

Step(t) == \/ Begin(t) \/ NotRunning(t) \/ RelFirst(t) \/ StopFirst(t) \/ RetryStop(t) \/ SetNotRunning(t) \/ Deref(t) \/ Force(t) \/ AlterGet(t) \/ SetPut(t) \/ SetLock(t) \/ SetBarge(t) \/ SetInstall(t)
           \/ Commute(t) \/ Ensure(t) \/ Send(t) \/ Throw(t) \/ CommitCAS(t) \/ CmtRelease(t) \/ CmtLock(t) \/ CmtSets(t)
           \/ CmtPoint(t) \/ CmtWrite(t) \/ Finally(t) \/ Notify(t) \/ Dispatch(t)
Ended(t) == th[t].pc \in {"done", "gaveup", "aborted"}
Next == (\E t \in Threads : Step(t)) \/ ((\A t \in Threads : Ended(t)) /\ UNCHANGED vars)
Spec == Init /\ [][Next]_vars

----------------------------------------------------------------------------
TypeOK == /\ \A r \in Refs : Len(hist[r]) \in 1..(MaxHist + 1) /\ (wlock[r] # None => rlock[r] \subseteq {wlock[r]})
          /\ \A t \in Threads : th[t].tries <= MaxTries
Active(t) == th[t].status \in {"RUNNING", "COMMITTING", "KILLED"}
ConsistentRead(rd, t) == /\ rd[2] <= th[t].rp /\ ~\E p \in log[rd[1]] : rd[2] < p /\ p <= th[t].rp
SnapshotReads   == \A t \in Threads : Active(t) => \A rd \in th[t].tx.reads  : ConsistentRead(rd, t)
CommuteSnapshot == \A t \in Threads : Active(t) => \A rd \in th[t].tx.creads : ConsistentRead(rd, t)
CommitRules == bad = {}
NoLostIncrement == (\A t \in Threads : Ended(t)) => \A r \in Refs : Newest(r).val = incs[r]
AtMostOnce == \A s \in SendIds : disp[s] <= 1 /\ (disp[s] = 1 => s \in committed)
SendsExactlyOnce == \A t \in Threads : th[t].pc = "done" => \A s \in committed : s[1] = t => disp[s] = 1
DelayNotPoisoned == delay # "poisoned"
NobodyGivesUp == \A t \in Threads : th[t].pc # "gaveup"
=============================================================================
