--------------------------- MODULE commit_locks ---------------------------
\* Lock protocol of LockingTransaction.run's commit (275-348) when client code runs under the write locks:
\* commute functions (298-301) and validators (310-314) may deref other refs.
\* tryWriteLock (113-125) waits at most 100 ms, then the transaction retries. doGet (404) and Ref.currentVal wait without limit.
EXTENDS Naturals, FiniteSets, Sequences, TLC
CONSTANTS Threads, Refs, Comm, CommReads, Sets, ValReads, MaxRetries, TimedReads
VARIABLES w, pc, todo, reads, held, retries, committed
vars == <<w, pc, todo, reads, held, retries, committed>>
MinOf(S) == CHOOSE x \in S : \A y \in S : x <= y
Init == /\ w = [r \in Refs |-> 0] /\ pc = [t \in Threads |-> "commute"] /\ todo = [t \in Threads |-> Comm[t]]
        /\ reads = [t \in Threads |-> {}] /\ held = [t \in Threads |-> {}] /\ retries = [t \in Threads |-> 0] /\ committed = {}
Written(t) == Comm[t] \cup Sets[t]
Retry(t) == /\ retries[t] < MaxRetries /\ retries' = [retries EXCEPT ![t] = @ + 1]
            /\ w' = [r \in Refs |-> IF w[r] = t THEN 0 ELSE w[r]] /\ held' = [held EXCEPT ![t] = {}]
            /\ pc' = [pc EXCEPT ![t] = "commute"] /\ todo' = [todo EXCEPT ![t] = Comm[t]] /\ reads' = [reads EXCEPT ![t] = {}] /\ UNCHANGED committed
Take(t, r) == w' = [w EXCEPT ![r] = t] /\ held' = [held EXCEPT ![t] = @ \cup {r}] /\ todo' = [todo EXCEPT ![t] = @ \ {r}]
Commute(t) == /\ pc[t] = "commute" /\ reads[t] = {}
   /\ IF todo[t] = {} THEN pc' = [pc EXCEPT ![t] = "sets"] /\ todo' = [todo EXCEPT ![t] = Sets[t]] /\ UNCHANGED <<w, reads, held, retries, committed>>
      ELSE LET r == MinOf(todo[t]) IN
           IF w[r] = 0 THEN Take(t, r) /\ reads' = [reads EXCEPT ![t] = CommReads[t][r] \ Written(t)] /\ UNCHANGED <<pc, retries, committed>>
           ELSE Retry(t)
LockSets(t) == /\ pc[t] = "sets"
   /\ IF todo[t] = {} THEN /\ pc' = [pc EXCEPT ![t] = "validate"] /\ reads' = [reads EXCEPT ![t] = (UNION {ValReads[r] : r \in Written(t)}) \ Written(t)]
                           /\ UNCHANGED <<w, todo, held, retries, committed>>
      ELSE LET r == MinOf(todo[t]) IN IF w[r] = 0 THEN Take(t, r) /\ UNCHANGED <<pc, reads, retries, committed>> ELSE Retry(t)
\* a deref made by client code while the write locks are held
Read(t) == \E r \in reads[t] :
   \/ w[r] \in {0, t} /\ reads' = [reads EXCEPT ![t] = @ \ {r}] /\ UNCHANGED <<w, pc, todo, held, retries, committed>>
   \/ TimedReads /\ w[r] \notin {0, t} /\ Retry(t)
Commit(t) == /\ pc[t] = "validate" /\ reads[t] = {} /\ pc' = [pc EXCEPT ![t] = "done"] /\ committed' = committed \cup {t}
             /\ w' = [r \in Refs |-> IF w[r] = t THEN 0 ELSE w[r]] /\ held' = [held EXCEPT ![t] = {}] /\ UNCHANGED <<todo, reads, retries>>
GaveUp(t) == retries[t] = MaxRetries
Next == \/ \E t \in Threads : Commute(t) \/ LockSets(t) \/ Read(t) \/ Commit(t)
        \/ ((\E t \in Threads : GaveUp(t)) \/ committed = Threads) /\ UNCHANGED vars
Spec == Init /\ [][Next]_vars
\* somebody waits for a lock without limit, in a cycle
Waits(t, u) == \E r \in reads[t] : w[r] = u /\ u # t /\ \A q \in reads[t] : w[q] \notin {0, t}
NoWaitCycle == TimedReads \/ (~(\E t, u \in Threads : t # u /\ Waits(t, u) /\ Waits(u, t))
               /\ ~(\E t, u, v \in Threads : Cardinality({t, u, v}) = 3 /\ Waits(t, u) /\ Waits(u, v) /\ Waits(v, t)))
=============================================================================
