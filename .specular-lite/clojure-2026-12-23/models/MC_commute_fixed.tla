---- MODULE MC_commute_fixed ----
EXTENDS stm
MCProg == [t \in Threads |-> CASE t = 1 -> <<[k |-> "deref", r |-> 1], [k |-> "commute", r |-> 2]>> [] t = 2 -> <<[k |-> "alter", r |-> 1], [k |-> "alter", r |-> 2]>>]
MCWatch == [r \in Refs |-> <<>>]
====
