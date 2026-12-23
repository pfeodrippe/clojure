---- MODULE MC_cl_oneside ----
EXTENDS commit_locks
T == 1..3
R == 1..3
C == <<{1}, {2, 3}, {}>>
CR == [t \in T |-> [r \in R |-> IF t = 1 THEN {2, 3} ELSE {}]]
S == <<{}, {}, {1, 2}>>
V == [r \in R |-> {}]
====
