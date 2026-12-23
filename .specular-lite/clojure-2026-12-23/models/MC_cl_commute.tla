---- MODULE MC_cl_commute ----
EXTENDS commit_locks
T == 1..2
R == 1..2
C == [t \in T |-> {t}]
CR == [t \in T |-> [r \in R |-> {3 - t}]]
S == [t \in T |-> {}]
V == [r \in R |-> {}]
====
