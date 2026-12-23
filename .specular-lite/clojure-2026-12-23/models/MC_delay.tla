---- MODULE MC_delay ----
EXTENDS stm
MCProg == [t \in Threads |-> CASE t = 1 -> <<[k |-> "force", r |-> 1]>> [] t = 2 -> <<[k |-> "alter", r |-> 1]>>]
MCWatch == [r \in Refs |-> <<>>]
====
