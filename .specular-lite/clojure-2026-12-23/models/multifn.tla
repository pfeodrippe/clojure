------------------------------ MODULE multifn ------------------------------
\* MultiFn.java getMethod (142-150), resetCache (127-140), findAndCacheBestMethod (160-226) for one dispatch value.
\* Hier: "global" = one hierarchy that a writer replaces; "bound" = every caller sees its own (dynamic var).
EXTENDS Naturals, TLC
CONSTANTS Threads, Mode, Calls, MaxVer
VARIABLES ver, cachedH, cache, pc, seen, ch, best, left, startVer, bad
vars == <<ver, cachedH, cache, pc, seen, ch, best, left, startVer, bad>>
None == 0      \* no cached method; a method is named by the hierarchy version that selects it
H(t) == IF Mode = "bound" THEN t ELSE ver
Init == ver = 1 /\ cachedH = 1 /\ cache = None /\ pc = [t \in Threads |-> "idle"] /\ seen = [t \in Threads |-> 0] /\ ch = [t \in Threads |-> 0]
        /\ best = [t \in Threads |-> 0] /\ left = [t \in Threads |-> Calls] /\ startVer = [t \in Threads |-> 0] /\ bad = FALSE
Go(t, l) == pc' = [pc EXCEPT ![t] = l]
Ret(t, m) == /\ Go(t, "idle") /\ left' = [left EXCEPT ![t] = @ - 1]
             /\ bad' = (bad \/ IF Mode = "bound" THEN m # t ELSE m < startVer[t])
Derive == Mode = "global" /\ ver < MaxVer /\ ver' = ver + 1 /\ UNCHANGED <<cachedH, cache, pc, seen, ch, best, left, startVer, bad>>
Check(t) == /\ pc[t] = "idle" /\ left[t] > 0 /\ startVer' = [startVer EXCEPT ![t] = H(t)]
            /\ Go(t, IF cachedH # H(t) THEN "reset" ELSE "lookup") /\ UNCHANGED <<ver, cachedH, cache, seen, ch, best, left, bad>>
Reset(t) == pc[t] = "reset" /\ cache' = None /\ cachedH' = H(t) /\ Go(t, "lookup") /\ UNCHANGED <<ver, seen, ch, best, left, startVer, bad>>
Lookup(t) == /\ pc[t] = "lookup" /\ IF cache # None THEN Ret(t, cache) ELSE Go(t, "find") /\ UNCHANGED <<left, bad>>
             /\ UNCHANGED <<ver, cachedH, cache, seen, ch, best, startVer>>
Find(t) == pc[t] = "find" /\ ch' = [ch EXCEPT ![t] = cachedH] /\ best' = [best EXCEPT ![t] = cachedH] /\ Go(t, "store") /\ UNCHANGED <<ver, cachedH, cache, seen, left, startVer, bad>>
Store(t) == /\ pc[t] = "store"
            /\ IF ch[t] = cachedH /\ cachedH = H(t) THEN cache' = best[t] /\ Ret(t, best[t]) /\ UNCHANGED cachedH
               ELSE cache' = None /\ cachedH' = H(t) /\ Go(t, "find") /\ UNCHANGED <<left, bad>>
            /\ UNCHANGED <<ver, seen, ch, best, startVer>>
Done == \A t \in Threads : left[t] = 0
Next == Derive \/ (\E t \in Threads : Check(t) \/ Reset(t) \/ Lookup(t) \/ Find(t) \/ Store(t)) \/ (Done /\ UNCHANGED vars)
Spec == Init /\ [][Next]_vars
RightMethod == ~bad
=============================================================================
