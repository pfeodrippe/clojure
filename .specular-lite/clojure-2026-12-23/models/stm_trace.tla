---- MODULE stm_trace ----
(* Trace validation: may stm.tla take the steps that real threads recorded? Every event says what the    *)
(* thread did and saw, and an interval [s, e] of a global clock around it. TLC may put the step anywhere in it.   *)
EXTENDS stm, StmData
VARIABLES ep, i, k          \* episode; next event of each thread; number of its current transaction
ASSUME TLCSet(999999, Eps)
Epc == TLCGet(999999)[ep]   \* TLC would evaluate Eps again in every step
tvars == <<vars, ep, i, k>>
Evs(t) == Epc.evs[t]
Progs(t) == Epc.progs[t]
Has(t) == i[t] <= Len(Evs(t))
Ev(t) == Evs(t)[i[t]]
Ready(t) == Has(t) /\ \A u \in Threads \ {t} : Has(u) => Ev(u).e > Ev(t).s
NoProg == [t \in Threads |-> <<>>]
NoWatch == [r \in Refs |-> <<>>]
TInit == /\ Init /\ ep \in DOMAIN Eps /\ i = [t \in Threads |-> 1] /\ k = [t \in Threads |-> 0]
Local(t) == \/ th[t].pc \in {"cmtCommute", "cmtSets"} /\ th[t].todo = {}
            \/ th[t].pc = "notify" \/ th[t].pc = "dispatch"
NextProg(t) == (k[t] = 0 \/ th[t].pc = "done") /\ k[t] < Len(Progs(t))
Silent(t) == Local(t) \/ NextProg(t)
DoSilent(t) == IF NextProg(t)
               THEN /\ k' = [k EXCEPT ![t] = @ + 1] /\ th' = [th EXCEPT ![t] = [InitTh EXCEPT !.code = Progs(t)[k[t] + 1]]]
                    /\ UNCHANGED <<shared, ghosts, ep, i>>
               ELSE (CmtRelease(t) \/ CmtSets(t) \/ Notify(t) \/ Dispatch(t)) /\ UNCHANGED <<ep, i, k>>
Ok(t) == th'[t].pc # "failing"
Failed(t) == th'[t].pc = "failing"
Saw(t, r) == IF r \in Dom(th[t].tx.vals) THEN [val |-> th[t].tx.vals[r], pt |-> -1] ELSE hist[r][MinOf(ReadAt(r, th[t].rp))]
OpR(t) == Op(t).r
Match(t, x) ==
  CASE x.k = "begin"      -> Begin(t) /\ lastPoint' = x.p
    [] x.k = "get"        -> (Deref(t) \/ AlterGet(t)) /\ Ok(t) /\ OpR(t) = x.r /\ Saw(t, x.r) = [val |-> x.v, pt |-> x.p]
    [] x.k = "getfault"   -> (Deref(t) \/ AlterGet(t)) /\ Failed(t) /\ OpR(t) = x.r
    [] x.k = "notrunning" -> NotRunning(t) /\ OpR(t) = x.r
    [] x.k = "stopped"    -> RetryStop(t)
    [] x.k = "setnotrunning" -> SetNotRunning(t)
    [] x.k = "setlock"    -> SetLock(t) /\ Ok(t) /\ OpR(t) = x.r /\ th'[t].pc = (IF x.v = 1 THEN "setBarge" ELSE "setInstall")
    [] x.k = "locktimeout" -> SetLock(t) /\ Failed(t) /\ ~Free(x.r)
    [] x.k = "locknewer"  -> SetLock(t) /\ Failed(t) /\ Newest(x.r).pt > th[t].rp
    [] x.k = "bail"       -> SetBarge(t) /\ Failed(t)
    [] x.k = "barge"      -> SetBarge(t) /\ Ok(t)
    [] x.k = "install"    -> SetInstall(t)
    [] x.k = "setput"     -> SetPut(t)
    [] x.k = "commute"    -> Commute(t) /\ OpR(t) = x.r /\ th'[t].tx.vals[x.r] = x.v + 1
    [] x.k = "ensure"     -> Ensure(t) /\ Ok(t) /\ OpR(t) = x.r
    [] x.k = "ensurefail" -> Ensure(t) /\ Failed(t) /\ OpR(t) = x.r
    [] x.k = "send"       -> Send(t)
    [] x.k = "cas"        -> CommitCAS(t) /\ Ok(t)
    [] x.k = "casfail"    -> CommitCAS(t) /\ Failed(t)
    [] x.k = "crel"       -> CmtRelease(t) /\ MinOf(th[t].todo) = x.r
    [] x.k = "clock"      -> CmtLock(t) /\ Ok(t) /\ MinOf(th[t].todo) = x.r /\ Newest(x.r).val = x.v
    [] x.k = "clockfail"  -> CmtLock(t) /\ Failed(t) /\ MinOf(th[t].todo) = x.r
    [] x.k = "cset"       -> CmtSets(t) /\ Ok(t) /\ x.r \in th[t].todo \ th'[t].todo
    [] x.k = "csetfail"   -> CmtSets(t) /\ Failed(t)
    [] x.k = "cpoint"     -> CmtPoint(t) /\ lastPoint' = x.p
    [] x.k = "cwrite"     -> CmtWrite(t) /\ x.r \in th[t].todo \ th'[t].todo /\ hist'[x.r][1].val = x.v /\ Len(hist'[x.r]) - 1 = x.p
    [] x.k = "committed"  -> CmtWrite(t) /\ th'[t].pc = "finally"
    [] x.k = "finally"    -> Finally(t) /\ Len(th[t].acts) = x.p
    [] OTHER -> FALSE
\* a stopped transaction may finish an operation only if that began before the stop
LateOk(t) == \A u \in Threads : th'[u].late /\ ~th[u].late => Has(u) /\ Ev(u).s < Ev(t).e
TNext == IF \E t \in Threads : Silent(t) THEN DoSilent(MinOf({t \in Threads : Silent(t)}))
         ELSE \/ \E t \in Threads : (RelFirst(t) \/ StopFirst(t)) /\ UNCHANGED <<ep, i, k>>
              \/ \E t \in Threads : Ready(t) /\ Match(t, Ev(t)) /\ LateOk(t) /\ i' = [i EXCEPT ![t] = @ + 1] /\ UNCHANGED <<ep, k>>
TSpec == TInit /\ [][TNext]_tvars
Total(A, e) == LET f[t \in 0..Cardinality(Threads)] == IF t = 0 THEN 0 ELSE f[t-1] + Len(A[e].evs[t]) IN f[Cardinality(Threads)]
Done(t) == i[t] - 1
Consumed == LET f[t \in 0..Cardinality(Threads)] == IF t = 0 THEN 0 ELSE f[t-1] + Done(t) IN f[Cardinality(Threads)]
ASSUME \A e \in DOMAIN Eps : TLCSet(e, <<-1>>)
Progress == LET n == Consumed IN IF n > TLCGet(ep)[1] THEN TLCSet(ep, <<n, i, [t \in Threads |-> IF Has(t) THEN Ev(t).k ELSE "-"], [t \in Threads |-> th[t].pc]>>) ELSE TRUE
Rejected == LET A == TLCGet(999999) IN {e \in DOMAIN A : TLCGet(e)[1] < Total(A, e)}
Report == LET Rej == Rejected IN
          /\ PrintT(<<"episodes", Len(Eps), "accepted", Len(Eps) - Cardinality(Rej)>>)
          /\ \A e \in Rej : PrintT(<<"rejected", e, "consumed", TLCGet(e), "of", Total(TLCGet(999999), e)>>)
\* on real executions too: the properties that make sense over several transactions
RealSnapshotReads == SnapshotReads
RealCommitRules == CommitRules
====
