;; usage: record_stm.clj OUT.tla MODULE EPISODES SEED JITTER THREADS REFS. Runs random small transactions with the instrumented copy of
;; LockingTransaction (put first with PRE_CP) and writes what each thread did as a TLA+ module.
(import '[clojure.lang Trace Trace$T] '[java.util.concurrent CyclicBarrier])
(let [[out module n seed jitter threads nrefs] *command-line-args*
      n (parse-long n) threads (parse-long threads) nrefs (parse-long nrefs) rnd (java.util.Random. (parse-long seed)) ri #(.nextInt rnd (int %))
      ag (agent nil) sent (atom 0)
      gen (fn [] (loop [ops [] i 0 len (inc (ri 4)) commuted #{}]
                   (if (= i len) ops
                     (let [r (inc (ri nrefs)) k (nth [:deref :alter :alter :commute :ensure :send] (ri 6)) k (if (and (= k :alter) (commuted r)) :commute k)]
                       (recur (conj ops [k r]) (inc i) len (if (= k :commute) (conj commuted r) commuted))))))
      episode (fn []
                (let [refs (vec (repeatedly nrefs #(ref 0))) progs (vec (repeatedly threads #(vec (repeatedly (inc (ri 2)) gen))))
                      waits (vec (repeatedly threads #(if (zero? (ri 6)) (+ 5 (ri 12)) 0)))
                      base (volatile! nil) bar (CyclicBarrier. threads) ts (mapv #(Trace$T. (int (inc %))) (range threads))]
                  (dosync (doseq [r refs] @r)) ;; one point, to learn the counter
                  (Trace/reset refs)
                  (let [th (mapv (fn [t] (Thread. (fn []
                                                    (.await bar)
                                                    (.set Trace/cur (ts t))
                                                    (doseq [p (progs t)]
                                                      (dosync (doseq [[k r] p :let [x (refs (dec r))]]
                                                                (when (pos? (waits t)) (Thread/sleep (long (waits t))))
                                                                (case k :deref @x :alter (alter x inc) :commute (commute x inc) :ensure (ensure x) :send (send ag (fn [_] (swap! sent inc) nil))))))
                                                    (.remove Trace/cur)))) (range threads))]
                    (run! #(.start ^Thread %) th) (run! #(.join ^Thread %) th))
                  {:progs progs :evs (mapv #(mapv vec (.evs ^Trace$T %)) ts)}))
      _ (set! Trace/jitter (int (parse-long jitter)))
      eps (vec (repeatedly n episode))
      norm (fn [{:keys [evs] :as e}]
             (let [base (dec (apply min (for [t evs [k _ _ p] t :when (= k "begin")] p)))]
               (assoc e :evs (mapv (fn [t] (mapv (fn [[k r v p s e]] [k r v (cond (#{"begin" "cpoint"} k) (- p base) (and (= k "get") (pos? p)) (max 0 (- p base)) :else p) s e]) t)) evs))))
      tup (fn [xs] (str "<<" (apply str (interpose "," xs)) ">>"))]
  (with-open [w (clojure.java.io/writer out)]
    (binding [*out* w]
      (println "---- MODULE" module "----") (println "EXTENDS Integers, Sequences") (println "E(k,r,v,p,s,e) == [k |-> k, r |-> r, v |-> v, p |-> p, s |-> s, e |-> e]") (println "O(k,r) == [k |-> k, r |-> r]")
      (doseq [[i e] (map-indexed vector (map norm eps))]
        (println (str "Ep" (inc i) " == [progs |-> " (tup (for [t (:progs e)] (tup (for [p t] (tup (for [[k r] p k (if (= k :ensure) [:ensure :deref] [k])] (str "O(\"" (name k) "\"," r ")")))))))
                      ", evs |-> " (tup (for [t (:evs e)] (tup (for [[k r v p s e] t] (str "E(\"" k "\"," r "," v "," p "," s "," e ")")))) ) "]")))
      (println (str "Eps == " (tup (map #(str "Ep" (inc %)) (range n))))) (println "====")))
  (println "episodes" n "events" (reduce + (for [e eps t (:evs e)] (count t))) (into (sorted-map) (frequencies (for [e eps t (:evs e) [k] t] k))))
  (shutdown-agents))
