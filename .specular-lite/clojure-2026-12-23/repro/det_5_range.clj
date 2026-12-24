;; bug 5: no user code runs between the two writes (Range.java:134-135), so the order can't be forced from outside.
;; This repeats until the first wrong reading instead, for at most a minute.
(println (clojure-version))
(defn enumerate [r] (loop [s (seq r) n 0] (if s (recur (next s) (inc n)) n)))
(let [end (+ (System/nanoTime) 60000000000)
      p (java.util.concurrent.Executors/newFixedThreadPool 4)]
  (loop [i 1]
    (let [r (range 0.0 300.0) gate (java.util.concurrent.CyclicBarrier. 4)
          ns (mapv deref (mapv (fn [_] (.submit p ^Callable (fn [] (.await gate) (enumerate r)))) (range 4)))]
      (cond (not= #{300} (set ns)) (println "round" i ": four threads count one (range 0.0 300.0):" ns)
            (< (System/nanoTime) end) (recur (inc i))
            :else (println "not seen in" i "rounds"))))
  (.shutdown p))
(shutdown-agents)
