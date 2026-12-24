package clojure.lang;
// Event recorder for the instrumented copies of LockingTransaction and LazySeq. An event has the clock before and
// after the step it describes, so that the checker may put the step anywhere inside that interval.
import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.LockSupport;
public class Trace {
  public static final AtomicLong clock = new AtomicLong();
  public static volatile boolean on = false;
  public static volatile int jitter = 0;          // one step in `jitter` pauses for up to 200 us
  static final Map<Object,Integer> ids = Collections.synchronizedMap(new IdentityHashMap<Object,Integer>());
  static final AtomicInteger nextId = new AtomicInteger();
  public static class T { public final int id; public final ArrayList<Object[]> evs = new ArrayList<Object[]>(); long failAt; boolean fail; public T(int id){this.id = id;} }
  public static final ThreadLocal<T> cur = new ThreadLocal<T>();
  public static T thread(int id){ T t = new T(id); cur.set(t); return t; }
  public static void reset(List refs){ ids.clear(); nextId.set(0); clock.set(0); for(Object r : refs) id(r); base = nextId.get(); }
  public static int id(Object o){ if(o == null) return 0; synchronized(ids){ Integer i = ids.get(o); if(i == null) ids.put(o, i = nextId.incrementAndGet()); return i; } }
  static void pause(){ int j = jitter; if(j > 0 && java.util.concurrent.ThreadLocalRandom.current().nextInt(j) == 0) LockSupport.parkNanos(java.util.concurrent.ThreadLocalRandom.current().nextInt(200000)); }
  public static long begin(){ if(cur.get() == null) return 0; pause(); return clock.incrementAndGet(); }
  public static void end(long s, String k, Object ref, Object val, long pt){
    T t = cur.get(); if(t == null) return;
    t.evs.add(new Object[]{k, ref == null ? 0 : id(ref), val instanceof Number ? ((Number) val).longValue() : 0L, pt, s, clock.incrementAndGet()}); pause(); }
  // a step that ends in `throw retryex`: the decision, and later (at the end of the finally block of run) "stopped"
  public static void fail(long s, String k, Object ref){ T t = cur.get(); if(t == null || t.fail) return; t.fail = true; t.failAt = clock.incrementAndGet();
    t.evs.add(new Object[]{k, ref == null ? 0 : id(ref), 0L, 0L, s, t.failAt}); pause(); }
  public static boolean failing(){ T t = cur.get(); return t != null && t.fail; }
  public static boolean known(Object o){ if(cur.get() == null) return false; Integer i = ids.get(o); return i != null && i <= base; }
  public static volatile int base = 0;            // ids up to this one are the objects under test
  public static void failed(){ T t = cur.get(); if(t == null || !t.fail) return; t.evs.add(new Object[]{"stopped", 0, 0L, 0L, t.failAt, clock.incrementAndGet()}); t.fail = false; }
}
