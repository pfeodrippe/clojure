;; No injected pauses. A lazy seq is made before a transaction and first read inside it.
;; Another thread changes the accounts. Every transaction below reports success.
(println "clojure" (clojure-version))
(defn round [n-accounts]
  (let [accounts (vec (repeatedly n-accounts #(ref {:open true :paid 0})))
        gate     (java.util.concurrent.CyclicBarrier. 2)
        other    (future (.await gate) (dotimes [_ 20] (dosync (doseq [a accounts] (alter a assoc :touched true)))))
        payer    (future (.await gate)
                   (let [open (filter (fn [a] (:open @a)) accounts)]       ; lazy, not realized yet
                     (dosync (doseq [a open] (alter a update :paid inc)))  ; pay every open account
                     :committed))]
    @other
    [@payer (reduce + (map #(:paid @%) accounts))]))
(let [n 5000 k 10
      res (doall (repeatedly n #(round k)))
      bad (remove (fn [[_ paid]] (= paid k)) res)]
  (println "transactions" n "| all committed without an exception:" (every? #(= :committed (first %)) res)
           "| transactions that silently paid fewer than" k "open accounts:" (count bad)
           "| accounts paid in those:" (frequencies (map second bad))))
(shutdown-agents)
