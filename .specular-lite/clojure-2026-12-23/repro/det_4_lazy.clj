;; bug 4 every time: the ref changes between the start of the transaction and the first read of the lazy seq
(println (clojure-version))
(let [accounts [(ref {:open true :paid 0})] open (filter (fn [a] (:open @a)) accounts)
      other (delay @(future (dosync (alter (first accounts) assoc :touched true))))]
  (println "transaction returned" (dosync @other (doseq [a open] (alter a update :paid inc)) :committed) ", account:" @(first accounts) ", open accounts now seen:" (count open)))
(shutdown-agents)
