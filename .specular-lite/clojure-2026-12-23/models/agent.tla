------------------------------- MODULE agent -------------------------------
(* clojure.lang.Agent at fa861c4e: the CAS queue, hand-over to an executor,  *)
(* error modes, restart-agent. One agent. Line numbers: Agent.java.          *)
EXTENDS Naturals, Sequences, FiniteSets
CONSTANTS Senders,      \* sender -> number of actions it sends
          Throws,       \* set of action ids that throw
          Mode,         \* "fail" | "continue"
          Restarts,     \* number of restart-agent calls available
          CanReject,    \* number of times the executor may reject a task
          ClearOK       \* restart-agent may use :clear-actions
VARIABLES q, err, exec, run, snd, rst, rejects, ran, sent, cleared, lost
vars == <<q, err, exec, run, snd, rst, rejects, ran, sent, cleared, lost>>
S == DOMAIN Senders
Idle == [pc |-> "idle", a |-> <<0, 0>>]
Init == /\ q = <<>> /\ err = FALSE
        /\ exec = {}                                   \* accepted by the executor, not started
        /\ run = {}                                    \* records [a, pc]: doRun in progress
        /\ snd = [s \in S |-> [pc |-> "check", n |-> 1, was |-> FALSE]]
        /\ rst = [pc |-> "idle", left |-> Restarts, a |-> <<0, 0>>, has |-> FALSE]
        /\ rejects = CanReject /\ ran = <<>> /\ sent = <<>> /\ cleared = {} /\ lost = {}
(* Action.execute (87-103): a rejection is swallowed, the action stays at the head of the queue *)
Execute(a) == \/ exec' = exec \cup {a} /\ UNCHANGED <<rejects, lost>>
              \/ rejects > 0 /\ rejects' = rejects - 1 /\ lost' = lost \cup {a} /\ UNCHANGED exec
NoExec == UNCHANGED <<exec, rejects, lost>>
(* dispatch (234-244): getError, then enqueue (258-269) *)
SndCheck(s) == /\ snd[s].pc = "check" /\ snd[s].n <= Senders[s]
               /\ snd' = IF err THEN [snd EXCEPT ![s].n = @ + 1] ELSE [snd EXCEPT ![s].pc = "cas"]   \* throws if failed
               /\ UNCHANGED <<q, err, run, rst, ran, sent, cleared>> /\ NoExec
SndCas(s) == /\ snd[s].pc = "cas"
             /\ q' = Append(q, <<s, snd[s].n>>) /\ sent' = Append(sent, <<s, snd[s].n>>)
             /\ snd' = [snd EXCEPT ![s] = IF q = <<>> /\ ~err THEN [@ EXCEPT !.pc = "exec"] ELSE [@ EXCEPT !.pc = "check", !.n = @ + 1]]
             /\ UNCHANGED <<err, run, rst, ran, cleared>> /\ NoExec
SndExec(s) == /\ snd[s].pc = "exec" /\ Execute(<<s, snd[s].n>>)
              /\ snd' = [snd EXCEPT ![s].pc = "check", ![s].n = @ + 1]
              /\ UNCHANGED <<q, err, run, rst, ran, sent, cleared>>
(* doRun (105-160) *)
Start(a) == /\ a \in exec /\ exec' = exec \ {a} /\ run' = run \cup {[a |-> a, pc |-> "pop"]}
            /\ ran' = Append(ran, a) /\ UNCHANGED <<q, err, snd, rst, rejects, sent, cleared, lost>>
Pop(r) == /\ r \in run /\ r.pc = "pop"                                                     \* 144-151
          /\ LET e == r.a \in Throws /\ Mode = "fail" IN
             /\ q' = Tail(q) /\ err' = e
             /\ run' = (run \ {r}) \cup (IF ~e /\ Tail(q) # <<>> THEN {[a |-> Head(Tail(q)), pc |-> "next"]} ELSE {})
          /\ UNCHANGED <<snd, rst, ran, sent, cleared>> /\ NoExec
NextExec(r) == /\ r \in run /\ r.pc = "next" /\ Execute(r.a) /\ run' = run \ {r}           \* 153-154
               /\ UNCHANGED <<q, err, snd, rst, ran, sent, cleared>>
(* restart (207-232), synchronized *)
RstCas == /\ rst.pc = "idle" /\ rst.left > 0 /\ err
          /\ \/ /\ rst' = [rst EXCEPT !.pc = IF q = <<>> THEN "idle" ELSE "exec", !.left = @ - 1, !.a = IF q = <<>> THEN <<0,0>> ELSE Head(q)]
                /\ err' = FALSE /\ UNCHANGED <<q, cleared>>
             \/ /\ ClearOK /\ q' = <<>> /\ err' = FALSE /\ cleared' = cleared \cup {q[i] : i \in 1..Len(q)}
                /\ rst' = [rst EXCEPT !.left = @ - 1]
          /\ UNCHANGED <<run, snd, ran, sent>> /\ NoExec
RstExec == /\ rst.pc = "exec" /\ Execute(rst.a) /\ rst' = [rst EXCEPT !.pc = "idle", !.a = <<0,0>>]
           /\ UNCHANGED <<q, err, run, snd, ran, sent, cleared>>
Quiet == /\ exec = {} /\ run = {} /\ rst.pc = "idle" /\ \A s \in S : snd[s].pc = "check" /\ snd[s].n > Senders[s]
Next == \/ \E s \in S : SndCheck(s) \/ SndCas(s) \/ SndExec(s)
        \/ \E a \in exec : Start(a)
        \/ \E r \in run : Pop(r) \/ NextExec(r)
        \/ RstCas \/ RstExec
        \/ (Quiet /\ UNCHANGED vars)
Spec == Init /\ [][Next]_vars
----------------------------------------------------------------------------
OneAtATime == Cardinality({r \in run : r.pc = "pop"}) + Cardinality(exec) <= 1
AtMostOnce == \A i, j \in 1..Len(ran) : i # j => ran[i] # ran[j]
InOrder == \A i, j \in 1..Len(ran) : i < j => \A k, l \in 1..Len(sent) : (sent[k] = ran[i] /\ sent[l] = ran[j]) => k < l
HasRunner == exec # {} \/ run # {} \/ rst.pc = "exec" \/ \E s \in S : snd[s].pc = "exec"
AgentNotStuck == (q # <<>> /\ ~err) => HasRunner
AllRunAtTheEnd == (Quiet /\ ~err) => \A i \in 1..Len(sent) : sent[i] \in cleared \/ \E j \in 1..Len(ran) : ran[j] = sent[i]
=============================================================================
