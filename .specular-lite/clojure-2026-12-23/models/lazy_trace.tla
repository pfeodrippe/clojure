---- MODULE lazy_trace ----
(* Trace validation of lazyseq.tla: see stm_trace.tla *)
EXTENDS lazyseq, LazyData, Integers
VARIABLES ep, i, ids       \* ids: model number of a seq object -> its identity in the real run
ASSUME TLCSet(999999, Eps)
Epc == TLCGet(999999)[ep]
tvars == <<vars, ep, i, ids>>
Evs(t) == Epc.evs[t]
Has(t) == i[t] <= Len(Evs(t))
Ev(t) == Evs(t)[i[t]]
Ready(t) == Has(t) /\ \A u \in Threads \ {t} : Has(u) => Ev(u).e > Ev(t).s
O(x) == IF x.r = 1 THEN "outer" ELSE "inner"
Both == {"outer", "inner"}
TInit == Init /\ ep \in DOMAIN Eps /\ i = [t \in Threads |-> 1] /\ ids = <<>>
\* the thread returned the object with identity x.p, or nil (0)
Same(v, x) == IF v = Nil THEN x.p = 0 /\ ids' = ids
              ELSE IF v[2] <= Len(ids) THEN ids[v[2]] = x.p /\ ids' = ids
              ELSE x.p # 0 /\ (\A j \in DOMAIN ids : ids[j] # x.p) /\ ids' = Append(ids, x.p)
Keep == ids' = ids
Threw(t) == faults' = faults + 1 /\ pc'[t] = "idle"
Kind(t) == IF tmp'[t] = Lazy THEN 1 ELSE IF tmp'[t] = Raw THEN 2 ELSE 0
Match(t, x) ==
  CASE x.k = "start"     -> Start(t) /\ tgt'[t] = O(x) /\ (IF x.v = 1 THEN pc'[t] = "lock" /\ Keep ELSE pc'[t] = "idle" /\ Same(s[O(x)], x))
    [] x.k = "lock"      -> Lock(t) /\ (IF x.v = 1 THEN pc'[t] = "force" /\ Keep ELSE pc'[t] = "idle" /\ Same(s[tgt[t]], x))
    [] x.k = "force"     -> Force(t) /\ pc'[t] = "take" /\ (x.v = 1) = (runs' # runs) /\ Keep
    [] x.k = "force-throws" -> Force(t) /\ Threw(t) /\ Keep
    [] x.k = "take"      -> Take(t) /\ Kind(t) = x.v /\ Keep
    [] x.k = "sval"      -> Sval(t) /\ (x.v = 1) = (pc'[t] = "svallock") /\ Keep
    [] x.k = "svallock"  -> SvalLock(t) /\ (x.v = 1) = (pc'[t] = "svalforce") /\ Keep
    [] x.k = "svalforce" -> SvalForce(t) /\ pc'[t] = "svalret" /\ (x.v = 1) = (runs' # runs) /\ Keep
    [] x.k = "svalforce-throws" -> SvalForce(t) /\ Threw(t) /\ Keep
    [] x.k = "svalret"   -> SvalRet(t) /\ Keep
    [] x.k = "conv"      -> Conv(t) /\ faults' = faults /\ Same(s'[tgt[t]], x)
    [] x.k = "conv-throws" -> Conv(t) /\ Threw(t) /\ Keep
    [] x.k = "stopped"   -> UNCHANGED vars /\ Keep
    [] OTHER -> FALSE
TNext == \E t \in Threads : Ready(t) /\ Match(t, Ev(t)) /\ i' = [i EXCEPT ![t] = @ + 1] /\ UNCHANGED ep
TSpec == TInit /\ [][TNext]_tvars
Sum(f) == LET g[t \in 0..Cardinality(Threads)] == IF t = 0 THEN 0 ELSE g[t-1] + f[t] IN g[Cardinality(Threads)]
Consumed == Sum([t \in Threads |-> i[t] - 1])
Total(A, e) == Sum([t \in Threads |-> Len(A[e].evs[t])])
ASSUME \A e \in DOMAIN Eps : TLCSet(e, <<-1>>)
Progress == LET n == Consumed IN IF n > TLCGet(ep)[1] THEN TLCSet(ep, <<n, i, [t \in Threads |-> IF Has(t) THEN Ev(t).k ELSE "-"], [t \in Threads |-> pc[t]]>>) ELSE TRUE
Rejected == LET A == TLCGet(999999) IN {e \in DOMAIN A : TLCGet(e)[1] < Total(A, e)}
Report == LET Rej == Rejected  A == TLCGet(999999) IN
          /\ PrintT(<<"episodes", Len(A), "accepted", Len(A) - Cardinality(Rej)>>)
          /\ \A e \in Rej : PrintT(<<"rejected", e, "consumed", TLCGet(e), "of", Total(A, e)>>)
====
