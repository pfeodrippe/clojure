---- MODULE MC_cl_cycle3 ----
EXTENDS commit_locks
T == 1..3
R == 1..3
C == [t \in T |-> {t}]
CR == [t \in T |-> [r \in R |-> {(t % 3) + 1}]]
S == [t \in T |-> {}]
V == [r \in R |-> {}]
====
