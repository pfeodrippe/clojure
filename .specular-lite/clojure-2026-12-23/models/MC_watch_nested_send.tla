---- MODULE MC_watch_nested_send ----
EXTENDS stm
MCProg == [t \in Threads |-> CASE t = 1 -> <<[k |-> "alter", r |-> 1], [k |-> "send", r |-> 1]>> [] t = 2 -> <<[k |-> "alter", r |-> 2], [k |-> "send", r |-> 1]>>]
MCWatch == [r \in Refs |-> CASE r = 1 -> <<[k |-> "send", r |-> 1], [k |-> "alter", r |-> 3]>> [] r = 2 -> <<[k |-> "send", r |-> 1], [k |-> "commute", r |-> 3]>> [] OTHER -> <<>>]
====
