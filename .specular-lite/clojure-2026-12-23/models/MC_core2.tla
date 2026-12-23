---- MODULE MC_core2 ----
EXTENDS stm
MCProg == [t \in Threads |-> CASE t = 1 -> <<[k |-> "deref", r |-> 1], [k |-> "ensure", r |-> 1], [k |-> "alter", r |-> 2], [k |-> "send", r |-> 1]>> [] t = 2 -> <<[k |-> "deref", r |-> 2], [k |-> "ensure", r |-> 2], [k |-> "alter", r |-> 1], [k |-> "send", r |-> 1]>>]
MCWatch == [r \in Refs |-> <<>>]
====
