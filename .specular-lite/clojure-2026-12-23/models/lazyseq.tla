----------------------------- MODULE lazyseq -----------------------------
\* LazySeq.java (fa861c4e): seq/realize/sval/unwrap/force with the ReentrantLock protocol.
\* Two objects: Outer's body returns Inner; Inner's body returns a raw Seqable (not a seq), e.g. an eduction.
\* A body that threw once has lost its cleared locals (^:once fn*): running it again yields an empty value.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS Threads, MaxFaults, Reads, OnlyTarget
VARIABLES lockField, owner, fnNull, cleared, sv, s, runs, convs, faults, pc, tgt, tmp, rets, left
vars == <<lockField, owner, fnNull, cleared, sv, s, runs, convs, faults, pc, tgt, tmp, rets, left>>
Obj == {"outer", "inner"}
None == <<"none">>   Raw == <<"raw">>   Empty == <<"empty">>   Lazy == <<"lazy">>   Nil == <<"nil">>
Init == /\ lockField = [o \in Obj |-> TRUE] /\ owner = [o \in Obj |-> 0] /\ fnNull = [o \in Obj |-> FALSE]
        /\ cleared = [o \in Obj |-> FALSE] /\ sv = [o \in Obj |-> None] /\ s = [o \in Obj |-> Nil]
        /\ runs = [o \in Obj |-> 0] /\ convs = 0 /\ faults = 0 /\ pc = [t \in Threads |-> "idle"]
        /\ tgt = [t \in Threads |-> "outer"] /\ tmp = [t \in Threads |-> None] /\ rets = {} /\ left = [t \in Threads |-> Reads]
Go(t, l) == pc' = [pc EXCEPT ![t] = l]
BodyValue(o) == IF cleared[o] THEN Empty ELSE IF o = "outer" THEN Lazy ELSE Raw
Return(t, o, v) == /\ rets' = rets \cup {<<o, v>>} /\ left' = [left EXCEPT ![t] = @ - 1] /\ Go(t, "idle")
\* seq(): volatile read of lock
Start(t) == /\ pc[t] = "idle" /\ left[t] > 0
            /\ \E o \in OnlyTarget : /\ tgt' = [tgt EXCEPT ![t] = o]
                 /\ IF lockField[o] THEN Go(t, "lock") /\ UNCHANGED <<rets, left>> ELSE Return(t, o, s[o])
            /\ UNCHANGED <<lockField, owner, fnNull, cleared, sv, s, runs, convs, faults, tmp>>
Lock(t) == /\ pc[t] = "lock" /\ owner[tgt[t]] = 0
           /\ IF lockField[tgt[t]] THEN owner' = [owner EXCEPT ![tgt[t]] = t] /\ Go(t, "force") /\ UNCHANGED <<rets, left>>
              ELSE owner' = owner /\ Return(t, tgt[t], s[tgt[t]])
           /\ UNCHANGED <<lockField, fnNull, cleared, sv, s, runs, convs, faults, tgt, tmp>>
\* body of o runs under o's lock; it may throw. next = label after success, fail releases every lock t holds
RunBody(t, o, next) ==
   IF fnNull[o] THEN Go(t, next) /\ UNCHANGED <<fnNull, cleared, sv, runs, faults, owner, left>>
   ELSE \/ /\ runs' = [runs EXCEPT ![o] = @ + 1] /\ sv' = [sv EXCEPT ![o] = BodyValue(o)] /\ fnNull' = [fnNull EXCEPT ![o] = TRUE]
           /\ Go(t, next) /\ UNCHANGED <<cleared, faults, owner, left>>
        \/ /\ faults < MaxFaults /\ faults' = faults + 1 /\ runs' = [runs EXCEPT ![o] = @ + 1] /\ cleared' = [cleared EXCEPT ![o] = TRUE]
           /\ owner' = [x \in Obj |-> IF owner[x] = t THEN 0 ELSE owner[x]] /\ Go(t, "idle") /\ left' = [left EXCEPT ![t] = @ - 1]
           /\ UNCHANGED <<fnNull, sv>>
Force(t) == /\ pc[t] = "force" /\ RunBody(t, tgt[t], "take") /\ UNCHANGED <<lockField, s, convs, tgt, tmp, rets>>
Take(t) == /\ pc[t] = "take" /\ tmp' = [tmp EXCEPT ![t] = sv[tgt[t]]] /\ sv' = [sv EXCEPT ![tgt[t]] = None]
           /\ Go(t, IF sv[tgt[t]] = Lazy THEN "sval" ELSE "conv")
           /\ UNCHANGED <<lockField, owner, fnNull, cleared, s, runs, convs, faults, tgt, rets, left>>
\* unwrap -> inner.sval()
Sval(t) == /\ pc[t] = "sval"
           /\ IF lockField["inner"] THEN Go(t, "svallock") /\ tmp' = tmp ELSE tmp' = [tmp EXCEPT ![t] = s["inner"]] /\ Go(t, "conv")
           /\ UNCHANGED <<lockField, owner, fnNull, cleared, sv, s, runs, convs, faults, tgt, rets, left>>
SvalLock(t) == /\ pc[t] = "svallock" /\ owner["inner"] = 0
               /\ IF lockField["inner"] THEN owner' = [owner EXCEPT !["inner"] = t] /\ Go(t, "svalforce") /\ tmp' = tmp
                  ELSE tmp' = [tmp EXCEPT ![t] = s["inner"]] /\ Go(t, "conv") /\ owner' = owner
               /\ UNCHANGED <<lockField, fnNull, cleared, sv, s, runs, convs, faults, tgt, rets, left>>
SvalForce(t) == /\ pc[t] = "svalforce" /\ RunBody(t, "inner", "svalret") /\ UNCHANGED <<lockField, s, convs, tgt, tmp, rets>>
SvalRet(t) == /\ pc[t] = "svalret" /\ tmp' = [tmp EXCEPT ![t] = sv["inner"]] /\ owner' = [owner EXCEPT !["inner"] = 0] /\ Go(t, "conv")
              /\ UNCHANGED <<lockField, fnNull, cleared, sv, s, runs, convs, faults, tgt, rets, left>>
\* s = RT.seq(ls); lock = null; unlock.  RT.seq on a raw Seqable starts a new iteration and may throw.
Conv(t) == /\ pc[t] = "conv"
           /\ \/ /\ LET v == tmp[t]
                        r == IF v = Raw THEN <<"seq", convs + 1>> ELSE IF v \in {None, Empty, Nil} THEN Nil ELSE v
                    IN /\ s' = [s EXCEPT ![tgt[t]] = r]
                       /\ convs' = (IF v = Raw THEN convs + 1 ELSE convs) /\ Return(t, tgt[t], r)
                 /\ lockField' = [lockField EXCEPT ![tgt[t]] = FALSE] /\ owner' = [owner EXCEPT ![tgt[t]] = 0] /\ faults' = faults
              \/ /\ tmp[t] = Raw /\ faults < MaxFaults /\ faults' = faults + 1 /\ owner' = [owner EXCEPT ![tgt[t]] = 0]
                 /\ Go(t, "idle") /\ left' = [left EXCEPT ![t] = @ - 1] /\ UNCHANGED <<s, convs, rets, lockField>>
           /\ UNCHANGED <<fnNull, cleared, sv, runs, tgt, tmp>>
Done == \A t \in Threads : pc[t] = "idle" /\ left[t] = 0
Next == (\E t \in Threads : Start(t) \/ Lock(t) \/ Force(t) \/ Take(t) \/ Sval(t) \/ SvalLock(t) \/ SvalForce(t) \/ SvalRet(t) \/ Conv(t)) \/ (Done /\ UNCHANGED vars)
Spec == Init /\ [][Next]_vars
\* properties
BodyOnce == faults = 0 => \A o \in Obj : runs[o] <= 1
StableValue == \A a, b \in rets : a[1] = b[1] => a[2] = b[2]
NoSilentEmpty == \A a \in rets : a[2] # Nil
OneIteration == convs <= 1
=============================================================================
