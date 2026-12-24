# usage: instrument.py <clojure repo> <out dir>; writes copies of two classes with calls to Trace; the repo is only read
import sys, os
src, out = sys.argv[1] + "/src/jvm/clojure/lang/", sys.argv[2] + "/clojure/lang/"
os.makedirs(out, exist_ok=True)
def patch(name, reps):
    t = open(src + name).read()
    for a, b in reps:
        assert t.count(a) == 1, (name, t.count(a), a)
        t = t.replace(a, b)
    open(out + name, "w").write(t)
patch("LockingTransaction.java", [
 ("\t\t\tgetReadPoint();\n", "\t\t\tlong tb = Trace.begin();\n\t\t\tgetReadPoint();\n"),
 ("\t\t\tinfo = new Info(RUNNING, startPoint);\n", "\t\t\tinfo = new Info(RUNNING, startPoint);\n\t\t\tTrace.end(tb, \"begin\", null, null, readPoint);\n"),
 # lock()
 ("\t\ttryWriteLock(ref);\n\t\tunlocked = false;\n", "\t\tlong ts = Trace.begin();\n\t\ttry { tryWriteLock(ref); } catch(RetryEx rx) { Trace.fail(ts, \"locktimeout\", ref); throw rx; }\n\t\tunlocked = false;\n"),
 ("\t\tif(ref.tvals != null && ref.tvals.point > readPoint)\n\t\t\tthrow retryex;\n\t\tInfo refinfo", "\t\tif(ref.tvals != null && ref.tvals.point > readPoint)\n\t\t\t{ Trace.fail(ts, \"locknewer\", ref); throw retryex; }\n\t\tInfo refinfo"),
 ("\t\t\tif(!barge(refinfo))\n\t\t\t\t{\n\t\t\t\tref.lock.writeLock().unlock();\n\t\t\t\tunlocked = true;\n", "\t\t\tTrace.end(ts, \"setlock\", ref, 1, 0); ts = -1; long tg = Trace.begin();\n\t\t\tif(!barge(refinfo))\n\t\t\t\t{\n\t\t\t\tTrace.fail(tg, \"bail\", ref);\n\t\t\t\tref.lock.writeLock().unlock();\n\t\t\t\tunlocked = true;\n"),
 ("\t\t\t\treturn blockAndBail(refinfo);\n\t\t\t\t}\n\t\t\t}\n\t\tref.tinfo = info;\n", "\t\t\t\treturn blockAndBail(refinfo);\n\t\t\t\t}\n\t\t\tTrace.end(tg, \"barge\", ref, null, 0);\n\t\t\t}\n\t\tif(ts != -1) Trace.end(ts, \"setlock\", ref, 0, 0);\n\t\ttin = Trace.begin();\n\t\tref.tinfo = info;\n"),
 ("\t\tif(!unlocked)\n\t\t\tref.lock.writeLock().unlock();\n", "\t\tif(!unlocked)\n\t\t\t{ ref.lock.writeLock().unlock(); if(tin >= 0) { Trace.end(tin, \"install\", ref, null, 0); tin = -1; } }\n"),
 ("Info info;\n", "Info info;\nlong tin = -1;\n"),
 # commit
 ("\t\t\tif(info.status.compareAndSet(RUNNING, COMMITTING))\n\t\t\t\t{\n", "\t\t\tlong tc = Trace.begin();\n\t\t\tif(!info.status.compareAndSet(RUNNING, COMMITTING)) Trace.fail(tc, \"casfail\", null); else\n\t\t\t\t{\n\t\t\t\tTrace.end(tc, \"cas\", null, null, 0);\n"),
 ("\t\t\t\t\treleaseIfEnsured(ref);\n\t\t\t\t\ttryWriteLock(ref);\n", "\t\t\t\t\tlong tr = Trace.begin();\n\t\t\t\t\treleaseIfEnsured(ref);\n\t\t\t\t\tTrace.end(tr, \"crel\", ref, null, 0);\n\t\t\t\t\tlong tl = Trace.begin();\n\t\t\t\t\ttry { tryWriteLock(ref); } catch(RetryEx rx) { Trace.fail(tl, \"clockfail\", ref); throw rx; }\n"),
 ("\t\t\t\t\tif(wasEnsured && ref.tvals != null && ref.tvals.point > readPoint)\n\t\t\t\t\t\tthrow retryex;\n", "\t\t\t\t\tif(wasEnsured && ref.tvals != null && ref.tvals.point > readPoint)\n\t\t\t\t\t\t{ Trace.fail(tl, \"clockfail\", ref); throw retryex; }\n"),
 ("\t\t\t\t\t\tif(!barge(refinfo))\n\t\t\t\t\t\t\tthrow retryex;\n", "\t\t\t\t\t\tif(!barge(refinfo))\n\t\t\t\t\t\t\t{ Trace.fail(tl, \"clockfail\", ref); throw retryex; }\n"),
 ("\t\t\t\t\tvals.put(ref, val);\n\t\t\t\t\tfor(CFn f", "\t\t\t\t\tvals.put(ref, val);\n\t\t\t\t\tTrace.end(tl, \"clock\", ref, val, 0);\n\t\t\t\t\tfor(CFn f"),
 ("\t\t\t\t\ttryWriteLock(ref);\n\t\t\t\t\tlocked.add(ref);\n\t\t\t\t\t}\n\n", "\t\t\t\t\tlong tl = Trace.begin();\n\t\t\t\t\ttry { tryWriteLock(ref); } catch(RetryEx rx) { Trace.fail(tl, \"csetfail\", ref); throw rx; }\n\t\t\t\t\tlocked.add(ref);\n\t\t\t\t\tTrace.end(tl, \"cset\", ref, null, 0);\n\t\t\t\t\t}\n\n"),
 ("\t\t\t\tlong commitPoint = getCommitPoint();\n", "\t\t\t\tlong tp = Trace.begin();\n\t\t\t\tlong commitPoint = getCommitPoint();\n\t\t\t\tTrace.end(tp, \"cpoint\", null, null, commitPoint);\n"),
 ("\t\t\t\t\tint hcount = ref.histCount();\n", "\t\t\t\t\tlong tw = Trace.begin();\n\t\t\t\t\tint hcount = ref.histCount();\n"),
 ("\t\t\t\t\tif(ref.getWatches().count() > 0)\n", "\t\t\t\t\tTrace.end(tw, \"cwrite\", ref, newval, ref.histCount());\n\t\t\t\t\tif(ref.getWatches().count() > 0)\n"),
 ("\t\t\t\tinfo.status.set(COMMITTED);\n", "\t\t\t\tlong td = Trace.begin();\n\t\t\t\tinfo.status.set(COMMITTED);\n\t\t\t\tTrace.end(td, \"committed\", null, null, 0);\n"),
 ("\t\t\tfor(int k = locked.size() - 1; k >= 0; --k)\n", "\t\t\tlong tf = Trace.begin();\n\t\t\tfor(int k = locked.size() - 1; k >= 0; --k)\n"),
 ("\t\t\tstop(done ? COMMITTED : RETRY);\n", "\t\t\tstop(done ? COMMITTED : RETRY);\n\t\t\tif(done) Trace.end(tf, \"finally\", null, null, actions.size()); else Trace.failed();\n"),
 ("\tactions.add(action);\n", "\tlong ta = Trace.begin();\n\tactions.add(action);\n\tTrace.end(ta, \"send\", null, null, 0);\n"),
 # doGet
 ("Object doGet(Ref ref){\n\tif(!info.running())\n\t\tthrow retryex;\n\tif(vals.containsKey(ref))\n\t\treturn vals.get(ref);\n", "Object doGet(Ref ref){\n\tlong tg = Trace.begin();\n\tif(!info.running())\n\t\t{ Trace.fail(tg, \"notrunning\", ref); throw retryex; }\n\tif(vals.containsKey(ref))\n\t\t{ Trace.end(tg, \"get\", ref, vals.get(ref), -1); return vals.get(ref); }\n"),
 ("\t\t\tif(ver.point <= readPoint)\n\t\t\t\treturn ver.val;\n", "\t\t\tif(ver.point <= readPoint)\n\t\t\t\t{ Trace.end(tg, \"get\", ref, ver.val, ver.point); return ver.val; }\n"),
 ("\tref.faults.incrementAndGet();\n", "\tref.faults.incrementAndGet();\n\tTrace.fail(tg, \"getfault\", ref);\n"),
 # doSet
 ("Object doSet(Ref ref, Object val){\n\tif(!info.running())\n\t\tthrow retryex;\n", "Object doSet(Ref ref, Object val){\n\tlong tg = Trace.begin();\n\tif(!info.running())\n\t\t{ Trace.fail(tg, \"setnotrunning\", ref); throw retryex; }\n"),
 ("\t\tlock(ref);\n\t\t}\n\tvals.put(ref, val);\n", "\t\tlock(ref);\n\t\t}\n\telse Trace.end(tg, \"setput\", ref, null, 0);\n\tvals.put(ref, val);\n"),
 # doEnsure
 ("void doEnsure(Ref ref){\n\tif(!info.running())\n\t\tthrow retryex;\n\tif(ensures.contains(ref))\n\t\treturn;\n", "void doEnsure(Ref ref){\n\tlong tg = Trace.begin();\n\tif(!info.running())\n\t\t{ Trace.fail(tg, \"notrunning\", ref); throw retryex; }\n\tif(ensures.contains(ref))\n\t\t{ Trace.end(tg, \"ensure\", ref, null, 0); return; }\n"),
 ("        ref.lock.readLock().unlock();\n        throw retryex;\n", "        ref.lock.readLock().unlock();\n        Trace.fail(tg, \"ensurefail\", ref);\n        throw retryex;\n"),
 ("\t\t\tblockAndBail(refinfo); \n\t\t\t}\n\t\t}\n\telse\n\t\tensures.add(ref);\n", "\t\t\tTrace.fail(tg, \"ensurefail\", ref);\n\t\t\tblockAndBail(refinfo); \n\t\t\t}\n\t\t}\n\telse\n\t\tensures.add(ref);\n\tTrace.end(tg, \"ensure\", ref, null, 0);\n"),
 # doCommute
 ("Object doCommute(Ref ref, IFn fn, ISeq args) {\n\tif(!info.running())\n\t\tthrow retryex;\n", "Object doCommute(Ref ref, IFn fn, ISeq args) {\n\tlong tg = Trace.begin();\n\tif(!info.running())\n\t\t{ Trace.fail(tg, \"notrunning\", ref); throw retryex; }\n"),
 ("\tArrayList<CFn> fns = commutes.get(ref);\n", "\tTrace.end(tg, \"commute\", ref, vals.get(ref), 0);\n\tArrayList<CFn> fns = commutes.get(ref);\n"),
])
L = open(src + "LazySeq.java").read()
a = L.index("// MUST be locked when called!"); b = L.index("public int count(){")
L = L[:a] + """// MUST be locked when called!  (instrumented: every step reports to Trace if this object is registered)
final private void force(String k) {
	long t = Trace.begin();
	if (fn != null) {
		try { sv = fn.invoke(); } catch(Throwable x) { Trace.fail(t, k + "-throws", this); throw Util.sneakyThrow(x); }
		fn = null;
		if(Trace.known(this)) Trace.end(t, k, this, 1, 0);
	}
	else if(Trace.known(this)) Trace.end(t, k, this, 0, 0);
}

final private Object sval() {
    boolean k = Trace.known(this);
    long t = Trace.begin();
    Lock l = lock;
    if(l != null) {
        if(k) Trace.end(t, "sval", this, 1, 0);
        t = Trace.begin();
        l.lock();
        try {
            if(lock != null) {
                if(k) Trace.end(t, "svallock", this, 1, 0);
                force("svalforce");
                t = Trace.begin();
                return sv;
            }
            if(k) Trace.end(t, "svallock", this, 0, 0);
            t = 0;
        } finally {
            l.unlock();
            if(k && t != 0 && !Trace.failing()) Trace.end(t, "svalret", this, 0, 0);
        }
        return s;
    }
    if(k) Trace.end(t, "sval", this, 0, 0);
    return s;
}

final private Object unwrap(Object ls){
    while(ls instanceof LazySeq) {
        ls = ((LazySeq) ls).sval();
        }
    return ls;
}

final private void realize() {
	boolean k = Trace.known(this);
	long t = Trace.begin();
	Lock l = lock;
	if(l != null) {
		l.lock();
		try {
            if(lock != null) {
                if(k) Trace.end(t, "lock", this, 1, 0);
                force("force");
                t = Trace.begin();
                Object ls = sv;
                sv = null;
                if(k) Trace.end(t, "take", this, ls == null ? 0 : ls instanceof LazySeq ? 1 : 2, 0);
                if(ls instanceof LazySeq)
                    ls = unwrap(ls);
                t = Trace.begin();
                try { s = RT.seq(ls); } catch(Throwable x) { if(k) Trace.fail(t, "conv-throws", this); throw Util.sneakyThrow(x); }
                lock = null;
                }
            else { if(k) Trace.end(t, "lock", this, 0, Trace.id(s)); t = 0; }
		    }
        finally {
			l.unlock();
			if(k && t != 0) { if(Trace.failing()) Trace.failed(); else Trace.end(t, "conv", this, 0, Trace.id(s)); }
		}
	}
	else if(k) Trace.end(t, "lock", this, 0, Trace.id(s));
}

public final ISeq seq(){
    boolean k = Trace.known(this);
    long t = Trace.begin();
    if(lock != null)
        { if(k) Trace.end(t, "start", this, 1, 0); realize(); }
    else if(k) Trace.end(t, "start", this, 0, Trace.id(s));
	return s;
}

""" + L[b:]
open(out + "LazySeq.java", "w").write(L)
