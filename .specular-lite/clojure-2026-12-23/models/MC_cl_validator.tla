---- MODULE MC_cl_validator ----
EXTENDS commit_locks
T == 1..2
R == 1..2
C == [t \in T |-> {}]
CR == [t \in T |-> [r \in R |-> {}]]
S == [t \in T |-> {t}]
V == [r \in R |-> {3 - r}]
====
