;; usage: record_lazy.clj OUT.tla EPISODES SEED JITTER THREADS FAULT%. Threads read an outer lazy seq whose body returns an inner one, whose
;; body returns something that is not a seq yet; bodies and the conversion may throw.
(import '[clojure.lang Trace Trace$T] '[java.util.concurrent CyclicBarrier ThreadLocalRandom])
(let [[out n seed jitter threads pct] *command-line-args* n (parse-long n) threads (parse-long threads) pct (parse-long pct)
      rnd (java.util.Random. (parse-long seed)) ri #(.nextInt rnd (int %))
      episode (fn []
                (let [budget (atom (ri 3))
                      boom! (fn [] (when (and (< (.nextInt (ThreadLocalRandom/current) 100) pct) (>= (swap! budget dec) 0)) (throw (Exception. "body"))))
                      pass (fn [x] (boom!) x)
                      raw (reify clojure.lang.Seqable (seq [_] (boom!) (list 1 2 3)))
                      inner (let [r raw] (lazy-seq (pass r)))
                      outer (let [i inner] (lazy-seq (pass i)))
                      reads (vec (repeatedly threads #(vec (repeatedly (inc (ri 3)) (fn [] (ri 2))))))
                      bar (CyclicBarrier. threads) ts (mapv #(Trace$T. (int (inc %))) (range threads))]
                  (Trace/reset [outer inner])
                  (let [th (mapv (fn [t] (Thread. (fn [] (.await bar) (.set Trace/cur (ts t))
                                                    (doseq [w (reads t)] (try (.seq ^clojure.lang.LazySeq (if (= w 0) outer inner)) (catch Exception _)))
                                                    (.remove Trace/cur)))) (range threads))]
                    (run! #(.start ^Thread %) th) (run! #(.join ^Thread %) th))
                  (mapv #(mapv vec (.evs ^Trace$T %)) ts)))
      _ (set! Trace/jitter (int (parse-long jitter)))
      eps (vec (repeatedly n episode))
      tup (fn [xs] (str "<<" (apply str (interpose "," xs)) ">>"))]
  (with-open [w (clojure.java.io/writer out)]
    (binding [*out* w]
      (println "---- MODULE LazyData ----") (println "EXTENDS Integers, Sequences") (println "E(k,r,v,p,s,e) == [k |-> k, r |-> r, v |-> v, p |-> p, s |-> s, e |-> e]")
      (doseq [[i e] (map-indexed vector eps)] (println (str "Ep" (inc i) " == [progs |-> 0, evs |-> " (tup (for [t e] (tup (for [[k r v p s e] t] (str "E(\"" k "\"," r "," v "," p "," s "," e ")"))))) "]")))
      (println (str "Eps == " (tup (map #(str "Ep" (inc %)) (range n))))) (println "====")))
  (println "episodes" n "events" (reduce + (for [e eps t e] (count t))) (into (sorted-map) (frequencies (for [e eps t e [k] t] k))))
  (shutdown-agents))
