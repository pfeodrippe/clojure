;; No injected pauses. set-validator! succeeds, yet the reference holds a value the validator rejects.
(println "clojure" (clojure-version))
(defn trial [mk upd]
  (let [r (mk 0) gate (java.util.concurrent.CyclicBarrier. 2)
        w (future (.await gate) (try (upd r) (catch IllegalStateException _ nil)))
        s (future (.await gate) (try (set-validator! r even?) true (catch IllegalStateException _ false)))]
    @w (and @s (odd? @r))))
(let [n 200000]
  (println "atom: validator installed over an invalid state:" (count (filter true? (repeatedly n #(trial atom (fn [r] (swap! r inc)))))) "of" n)
  (println "ref:  validator installed over an invalid state:" (count (filter true? (repeatedly n #(trial ref (fn [r] (dosync (alter r inc))))))) "of" n))
(shutdown-agents)
