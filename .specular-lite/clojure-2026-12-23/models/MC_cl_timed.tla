---- MODULE MC_cl_timed ----
EXTENDS commit_locks
T == 1..3
R == 1..3
C == [t \in T |-> {t}]
CR == [t \in T |-> [r \in R |-> {(t % 3) + 1}]]
S == <<{2}, {3}, {}>>
V == [r \in R |-> {}]
====
