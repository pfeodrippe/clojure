------------------------------- MODULE range -------------------------------
(* clojure.lang.Range (generic range) read by several threads through next(). *)
(* Fields _chunk, _chunkNext, _next are volatile. Range.java at fa861c4e.     *)
(* A range of Total chunks of Size elements; nodes are created on demand.     *)
EXTENDS Naturals, Sequences, FiniteSets
CONSTANTS Threads, Total, Size, ChunkNextFirst
VARIABLES nodes, pos, seen
vars == <<nodes, pos, seen>>
Nil == 0
(* node: base = index of its first element; chunk = number of elements left in the realized chunk, 0 = null;
   cn = node id of _chunkNext or Nil; nx = node id of _next, or Nil *)
Node(b, c, cn) == [base |-> b, chunk |-> c, cn |-> cn, nx |-> Nil]
Init == /\ nodes = <<Node(0, 0, Nil)>>
        /\ pos = [t \in Threads |-> [pc |-> "next", n |-> 1, new |-> Nil]]
        /\ seen = [t \in Threads |-> 1]        \* elements read so far (first of the head)
N == Total * Size
Left(b) == Size - (b % Size)                   \* forceChunk always starts at a chunk boundary in this shape
Last(b) == b + Left(b) >= N
Goto(t, pc) == pos' = [pos EXCEPT ![t].pc = pc]
Arrive(t, id) == /\ pos' = [pos EXCEPT ![t] = [pc |-> "next", n |-> id, new |-> Nil]] /\ seen' = [seen EXCEPT ![t] = @ + 1]
End(t) == pos' = [pos EXCEPT ![t].pc = "end"] /\ UNCHANGED seen
(* next(): if(_next != null) return _next; forceChunk(): if(_chunk != null) return *)
NextStart(t) == /\ pos[t].pc = "next"
                /\ LET d == nodes[pos[t].n] IN
                   IF d.nx # Nil THEN Arrive(t, d.nx) /\ UNCHANGED nodes
                   ELSE Goto(t, IF d.chunk # 0 THEN "build" ELSE "force1") /\ UNCHANGED <<nodes, seen>>
(* full intermediate chunk (132-135): two volatile writes, in the order of the code or the other way round *)
WriteChunk(i) == nodes' = [nodes EXCEPT ![i].chunk = Left(nodes[i].base)]
WriteCN(i) == nodes' = Append([nodes EXCEPT ![i].cn = Len(nodes) + 1], Node(nodes[i].base + Left(nodes[i].base), 0, Nil))
Force1(t) == /\ pos[t].pc = "force1" /\ UNCHANGED seen
             /\ LET i == pos[t].n IN
                IF Last(nodes[i].base) THEN WriteChunk(i) /\ Goto(t, "build")
                ELSE /\ (IF ChunkNextFirst THEN WriteCN(i) ELSE WriteChunk(i)) /\ Goto(t, "force2")
Force2(t) == /\ pos[t].pc = "force2" /\ UNCHANGED seen /\ Goto(t, "build")
             /\ LET i == pos[t].n IN IF ChunkNextFirst THEN WriteChunk(i) ELSE WriteCN(i)
(* rest of next(): read _chunkNext, then publish _next; or chunkedNext() *)
Build(t) == /\ pos[t].pc = "build"
            /\ LET i == pos[t].n  d == nodes[i] IN
               IF d.chunk > 1
               THEN /\ nodes' = Append(nodes, Node(d.base + 1, d.chunk - 1, d.cn))        \* reads _chunkNext
                    /\ pos' = [pos EXCEPT ![t].pc = "publish", ![t].new = Len(nodes) + 1] /\ UNCHANGED seen
               ELSE /\ UNCHANGED nodes /\ (IF d.cn = Nil THEN End(t) ELSE Arrive(t, d.cn))
Publish(t) == /\ pos[t].pc = "publish"
              /\ nodes' = [nodes EXCEPT ![pos[t].n].nx = pos[t].new]
              /\ Arrive(t, pos[t].new)
Next == \/ \E t \in Threads : NextStart(t) \/ Force1(t) \/ Force2(t) \/ Build(t) \/ Publish(t)
        \/ ((\A t \in Threads : pos[t].pc = "end") /\ UNCHANGED vars)
Spec == Init /\ [][Next]_vars
NoTruncation == \A t \in Threads : pos[t].pc = "end" => seen[t] = N
(* what a later, single reader would get by following the published fields *)
RECURSIVE Later(_)
Later(i) == LET d == nodes[i] IN
  IF d.nx # Nil THEN 1 + Later(d.nx) ELSE IF d.chunk = 0 THEN N - d.base
  ELSE IF d.chunk > 1 THEN d.chunk + (IF d.cn = Nil THEN 0 ELSE Later(d.cn)) ELSE 1 + (IF d.cn = Nil THEN 0 ELSE Later(d.cn))
StillWholeAfterwards == (\A t \in Threads : pos[t].pc = "end") => Later(1) = N
=============================================================================
