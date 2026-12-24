;; bug 3 every time: the ref changes between the start of the transaction and the first force of the delay
(println (clojure-version))
(let [r (ref 1) d (delay (inc @r)) other (delay @(future (dosync (alter r inc))))]
  (println "transaction:" (try (dosync @other (force d)) (catch Throwable t (str t))))
  (println "later, outside any transaction:" (try (force d) (catch Throwable t (str t)))))
(shutdown-agents)
