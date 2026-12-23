---- MODULE MC_watch_abort ----
EXTENDS stm
MCProg == [t \in Threads |-> CASE t = 1 -> <<[k |-> "alter", r |-> 1], [k |-> "send", r |-> 1]>>]
MCWatch == [r \in Refs |-> CASE r = 1 -> <<[k |-> "alter", r |-> 2], [k |-> "throw", r |-> 1]>> [] OTHER -> <<>>]
====
