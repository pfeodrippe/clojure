# writes the model-checking modules and configs for stm.tla (each differs only in programs and flags)
def op(k, r=1): return '[k |-> "%s", r |-> %d]' % (k, r)
def prog(ops): return "<<" + ", ".join(op(*o) for o in ops) + ">>"
CORE = ["TypeOK", "SnapshotReads", "CommitRules", "NoLostIncrement", "AtMostOnce", "SendsExactlyOnce", "DelayNotPoisoned"]
def write(name, threads, refs, progs, watch, invs, tries=3, hist=1, fa="FALSE", fd="FALSE", fc="FALSE"):
    with open(name + ".tla", "w") as f:
        f.write("---- MODULE %s ----\nEXTENDS stm\n" % name)
        f.write("MCProg == [t \\in Threads |-> CASE " + " [] ".join("t = %d -> %s" % (i + 1, prog(p)) for i, p in enumerate(progs)) + "]\n")
        f.write("MCWatch == [r \\in Refs |-> <<>>]\n====\n" if not watch else "MCWatch == [r \\in Refs |-> CASE " + " [] ".join(["r = %d -> %s" % (r, prog(w)) for r, w in watch.items()] + ["OTHER -> <<>>"]) + "]\n====\n")
    with open(name + ".cfg", "w") as f:
        f.write("SPECIFICATION Spec\nCONSTANTS\n  Threads = {%s}\n  Refs = {%s}\n  Prog <- MCProg\n  Watch <- MCWatch\n" % (
            ",".join(str(i + 1) for i in range(threads)), ",".join(str(i + 1) for i in range(refs))))
        f.write("  MaxTries = %d\n  MaxHist = %d\n  FixActions = %s\n  FixDelay = %s\n  FixCommute = %s\n" % (tries, hist, fa, fd, fc))
        for i in invs: f.write("INVARIANT %s\n" % i)
# baseline STM, no watches, no delay
write("MC_core2", 2, 2, [[("deref",1),("ensure",1),("alter",2),("send",)], [("deref",2),("ensure",2),("alter",1),("send",)]], {}, CORE, tries=4, hist=2)
write("MC_core3", 3, 2, [[("deref",1),("deref",2),("alter",1),("send",)], [("alter",2),("alter",1)], [("commute",1),("commute",2),("send",)]], {}, CORE)
write("MC_mix3", 3, 2, [[("ensure",1),("commute",1),("alter",2)], [("alter",1),("deref",2),("ensure",2)], [("commute",2),("deref",1)]], {}, CORE)
# scenario 1: refs 1 and 2 are private to a thread, their watch runs a transaction on the shared ref 3
W = {1: [("commute",3)], 2: [("alter",3)]}
P = [[("alter",1),("send",)], [("alter",2),("send",)]]
write("MC_watch_tx", 2, 3, P, {1: [("alter",3)], 2: [("alter",3)]}, CORE)
write("MC_watch_tx_fixed", 2, 3, P, {1: [("alter",3)], 2: [("alter",3)]}, CORE, fa="TRUE", tries=4)
write("MC_watch_abort", 1, 2, [[("alter",1),("send",)]], {1: [("alter",2),("throw",)]}, CORE)
write("MC_watch_throws", 1, 1, [[("alter",1),("send",)]], {1: [("watch-throws",)]}, CORE)
write("MC_watch_nested_send", 2, 3, P, {1: [("send",),("alter",3)], 2: [("send",),("commute",3)]}, CORE, fa="TRUE", tries=4)
# scenario 2: commute's in-transaction value
write("MC_commute", 2, 2, [[("deref",1),("commute",2)], [("alter",1),("alter",2)]], {}, CORE + ["CommuteSnapshot"])
write("MC_commute_fixed", 2, 2, [[("deref",1),("commute",2)], [("alter",1),("alter",2)]], {}, CORE + ["CommuteSnapshot"], fc="TRUE", tries=4, hist=2)
# scenario 3: a delay that reads a ref, forced in a transaction
write("MC_delay", 2, 1, [[("force",1)], [("alter",1)]], {}, CORE)
write("MC_delay_fixed", 2, 1, [[("force",1)], [("alter",1)]], {}, CORE + ["NobodyGivesUp"], fd="TRUE", tries=4)
