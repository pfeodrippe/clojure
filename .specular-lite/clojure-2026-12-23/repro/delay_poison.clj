;; No injected pauses, refs with default history settings.
;; `total` is a delay whose body reads two refs. Transactions force it while another thread updates the refs.
(println "clojure" (clojure-version))
(defn round []
  (let [a (ref 0) b (ref 0)
        total (delay (+ @a @b))
        gate  (java.util.concurrent.CyclicBarrier. 2)
        w (future (.await gate) (dotimes [_ 50] (dosync (alter a inc) (alter b inc))))
        r (future (.await gate)
                  (try (dosync (force total)) (catch Throwable t (.getMessage t))))]
    @w [@r total]))
(let [n 20000
      res (doall (repeatedly n round))
      poisoned (filter (fn [[_ d]] (try (force d) false (catch Throwable t (= "clojure.lang.LockingTransaction$RetryEx" (.getName (class t)))))) res)]
  (println "delays" n "| delays that throw RetryEx on every later force, also outside any transaction:" (count poisoned))
  (when-let [[r d] (first poisoned)]
    (println "the transaction that forced it ended with:" r)
    (println "forced again now, no transaction:" (try (force d) (catch Throwable t (str t))))
    (println "in a new, uncontended transaction:" (try (dosync (force d)) (catch Throwable t (str t))))))
(shutdown-agents)
