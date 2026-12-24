---- MODULE MC_core3r ----
EXTENDS stm
MCProg == [t \in Threads |-> CASE t = 1 -> <<[k |-> "deref", r |-> 1], [k |-> "deref", r |-> 2], [k |-> "alter", r |-> 1], [k |-> "send", r |-> 1]>> [] t = 2 -> <<[k |-> "alter", r |-> 2], [k |-> "alter", r |-> 1]>> [] t = 3 -> <<[k |-> "commute", r |-> 1], [k |-> "commute", r |-> 2], [k |-> "send", r |-> 1]>>]
MCWatch == [r \in Refs |-> <<>>]
====
