---- MODULE MC_watch_throws ----
EXTENDS stm
MCProg == [t \in Threads |-> CASE t = 1 -> <<[k |-> "alter", r |-> 1], [k |-> "send", r |-> 1]>>]
MCWatch == [r \in Refs |-> CASE r = 1 -> <<[k |-> "watch-throws", r |-> 1]>> [] OTHER -> <<>>]
====
