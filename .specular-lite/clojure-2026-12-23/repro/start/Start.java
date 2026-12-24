// Start NAME1 NAME2 [DELAY_US]: the first use of Clojure in this JVM happens in two threads at once, through two different entry points
import java.util.concurrent.*;
public class Start {
  static Object touch(String s) throws Exception {
    switch (s) {
      case "var": return clojure.java.api.Clojure.var("clojure.core", "inc").invoke(1);
      case "read": return clojure.java.api.Clojure.read("{:a [1 2]}");
      case "init": return Class.forName("app.core__init");
      case "record": return Class.forName("app.core.Point").getConstructor(Object.class, Object.class).newInstance(1, 2);
      case "genclass": return Class.forName("app.Main").getConstructor().newInstance();
      case "genstatic": return Class.forName("app.Main").getMethod("add", long.class).invoke(null, 1L);
      case "genclass2": return Class.forName("app.Other").getConstructor().newInstance();
      case "protocol": return Class.forName("app.core.Shape").getMethods().length;
      case "fn": return Class.forName("app.core$plus").getConstructor().newInstance();
      case "keyword": return clojure.lang.Keyword.intern("a", "b");
      case "map": return clojure.lang.PersistentHashMap.EMPTY.assoc("a", 1);
      case "vector": return clojure.lang.PersistentVector.create(1, 2);
      case "symbol": return clojure.lang.Symbol.intern("a/b");
      // a Java program that reads serialized Clojure data (written by start.sh): map.ser = {1 2, "a" [1 2]}, vec.ser = [1 2 3], set.ser = #{1.5 "x"}, kw.ser = :a/b, rec.ser = a record
      case "map.ser": case "vec.ser": case "set.ser": case "kw.ser": case "rec.ser":
        try (java.io.ObjectInputStream in = new java.io.ObjectInputStream(new java.io.FileInputStream(System.getProperty("ser") + "/" + s))) { Object o = in.readObject(); if (o instanceof java.util.Map) ((java.util.Map) o).get(1L); if (o instanceof java.util.Set) ((java.util.Set) o).contains(1.5); return o; }
      case "rt": return clojure.lang.RT.var("clojure.core", "inc").invoke(1);
      case "langvar": return clojure.lang.Var.intern(clojure.lang.Symbol.intern("x"), clojure.lang.Symbol.intern("y"));
      case "ns": return clojure.lang.Namespace.findOrCreate(clojure.lang.Symbol.intern("x"));
      case "compiler": return clojure.lang.Compiler.specials;
      case "agent": return new clojure.lang.Agent(1);
      case "atom": return new clojure.lang.Atom(1);
      case "edn": return clojure.lang.EdnReader.readString("[1]", clojure.lang.PersistentHashMap.EMPTY);
      case "lisp": return clojure.lang.LispReader.read(new java.io.PushbackReader(new java.io.StringReader("[1]")), clojure.lang.PersistentHashMap.EMPTY);
      default: throw new IllegalArgumentException(s);
    }
  }
  public static void main(String[] a) throws Exception {
    CyclicBarrier b = new CyclicBarrier(2); long delay = a.length > 2 ? Long.parseLong(a[2]) : 0; Thread[] ts = new Thread[2]; String[] out = new String[2];
    for (int i = 0; i < 2; i++) { int k = i; ts[i] = new Thread(() -> { try { b.await(); if (k == 1 && delay > 0) { long e = System.nanoTime() + delay * 1000; while (System.nanoTime() < e) Thread.onSpinWait(); } Object r = touch(a[k]); out[k] = "ok"; } catch (Throwable t) { Throwable c = t; while (c.getCause() != null) c = c.getCause(); out[k] = c.toString(); } }, a[i]); ts[i].setDaemon(true); ts[i].start(); }
    long end = System.currentTimeMillis() + 5000; for (Thread t : ts) t.join(Math.max(1, end - System.currentTimeMillis()));
    boolean hang = ts[0].isAlive() || ts[1].isAlive();
    System.out.println((hang ? "HANG " : "done ") + a[0] + " " + a[1] + " " + delay + " " + out[0] + " " + out[1]);
    if (hang) for (Thread t : ts) { System.out.println("  " + t.getName() + " " + t.getState()); int n = 0; for (StackTraceElement e : t.getStackTrace()) if (n++ < 200 && (e.getMethodName().equals("<clinit>") || n < 4)) System.out.println("      " + e); }
    Runtime.getRuntime().halt(hang ? 1 : 0);
  }
}
