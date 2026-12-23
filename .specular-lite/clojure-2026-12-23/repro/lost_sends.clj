;; No injected pauses. Each transaction increments a ref and sends one action to an agent.
;; A watch on the ref records the change in another ref, in its own (small) transaction.
(println "clojure" (clojure-version))
(defn run [label threads n with-watch?]
  (let [accounts (vec (repeatedly threads #(ref 0)))   ; one per thread: the outer transactions never conflict
        audit    (ref 0)                               ; shared: the watch's transactions do
        mailer   (agent 0)
        fails    (atom 0)]
    (when with-watch?
      (doseq [a accounts] (add-watch a :audit (fn [_ _ _ _] (dosync (alter audit inc))))))
    (run! deref (doall (for [a accounts]
                         (future (dotimes [_ n]
                                   (try (dosync (alter a inc) (send mailer inc))
                                        (catch Throwable _ (swap! fails inc))))))))
    (await mailer)
    (println label "transactions committed" (reduce + (map deref accounts)) "| exceptions" @fails
             "| audit entries" @audit "| agent actions run" @mailer
             "| actions LOST" (- (reduce + (map deref accounts)) @mailer))))
(run "no watch  " 4 20000 false)
(run "with watch" 4 20000 true)
(shutdown-agents)
