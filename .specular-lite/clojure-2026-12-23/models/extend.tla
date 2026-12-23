------------------------------- MODULE extend -------------------------------
(* clojure.core/extend on one protocol by several threads (core_deftype.clj): *)
(*   (-reset-methods (alter-var-root (:var proto) assoc-in [:impls atype] m)) *)
(* -reset-methods (643-646) binds every method var to a new fn whose cache    *)
(* holds the protocol value it was given. A call finds implementations there. *)
EXTENDS Naturals, FiniteSets
CONSTANTS Types, Methods, Fixed       \* one thread per type; Fixed: -reset-methods reads the var again, under one lock
VARIABLES impls, meth, th, lock
vars == <<impls, meth, th, lock>>
Init == /\ impls = {} /\ meth = [m \in Methods |-> {}] /\ lock = "free"
        /\ th = [t \in Types |-> [pc |-> "alter", p |-> {}, todo |-> Methods]]
Alter(t) == /\ th[t].pc = "alter" /\ (Fixed => lock = "free")
            /\ impls' = impls \cup {t}                                  \* alter-var-root is synchronized on the var
            /\ th' = [th EXCEPT ![t] = [@ EXCEPT !.pc = "reset", !.p = impls \cup {t}]]
            /\ lock' = (IF Fixed THEN "held" ELSE lock) /\ UNCHANGED meth
Reset(t) == /\ th[t].pc = "reset"
            /\ \E m \in th[t].todo :                                    \* .bindRoot, one method var at a time
                 /\ meth' = [meth EXCEPT ![m] = th[t].p]
                 /\ th' = [th EXCEPT ![t].todo = @ \ {m}, ![t].pc = IF th[t].todo = {m} THEN "done" ELSE "reset"]
                 /\ lock' = IF Fixed /\ th[t].todo = {m} THEN "free" ELSE lock
            /\ UNCHANGED impls
Done == \A t \in Types : th[t].pc = "done"
Next == (\E t \in Types : Alter(t) \/ Reset(t)) \/ (Done /\ UNCHANGED vars)
Spec == Init /\ [][Next]_vars
ExtensionsUsable == Done => \A m \in Methods : meth[m] = impls           \* extends? answers from impls, calls from meth
=============================================================================
