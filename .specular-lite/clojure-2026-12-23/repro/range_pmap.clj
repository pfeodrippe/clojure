;; No injected pauses. The usual way to meet the range race: one constant grid, used by parallel tasks.
(println "clojure" (clojure-version))
(let [rounds 20000 res (atom {}) perm (atom 0)]
  (dotimes [_ rounds]
    (let [grid (range 0 1 0.005)                                   ; 200 points
          sums (doall (pmap (fn [k] (count (doall (map #(* k %) grid)))) [1 2 3 4]))]
      (when (some #(not= 200 %) sums) (swap! res update (vec sums) (fnil inc 0))
        (when (not= 200 (count (map identity grid))) (swap! perm inc)))))
  (println "rounds" rounds "| rounds where a task silently saw fewer than 200 points:" (reduce + (vals @res))
           "| grid still short for later readers:" @perm "| examples" (take 4 (keys @res))))
(shutdown-agents)
