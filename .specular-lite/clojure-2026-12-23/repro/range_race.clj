;; No injected pauses. Several threads walk one shared, immutable (range ...) of non-long numbers.
(defn enumerate [r] (loop [s (seq r) n 0] (if s (recur (next s) (inc n)) n)))
(defn demo [label mk expected threads rounds]
  (let [t0 (System/nanoTime)
        bad (atom []) perm (atom 0)]
    (dotimes [i rounds]
      (let [r (mk) gate (java.util.concurrent.CyclicBarrier. threads)
            futs (doall (repeatedly threads #(future (.await gate) (enumerate r))))
            res (mapv deref futs)]
        (when-not (every? #(= expected %) res)
          (swap! bad conj res)
          ;; the same range, read again later by one thread
          (when-not (= expected (enumerate r)) (swap! perm inc)))))
    (println label "expected" expected "elements; rounds" rounds "; rounds with a truncated reading:" (count @bad)
             "; still truncated when re-read afterwards:" @perm "; example:" (first @bad)
             "; ms" (quot (- (System/nanoTime) t0) 1000000))))
(println "clojure" (clojure-version))
(let [rounds (Long/parseLong (or (first *command-line-args*) "20000"))]
  (demo "double (range 0.0 300.0)     " #(range 0.0 300.0) 300 4 rounds)
  (demo "ratio  (range 0 10 1/30)     " #(range 0 10 1/30) 300 4 rounds)
  (demo "bigint (range 0N 300N)       " #(range 0N 300N) 300 4 rounds)
  (demo "long   (range 300) [control] " #(range 300) 300 4 rounds))
(shutdown-agents)
