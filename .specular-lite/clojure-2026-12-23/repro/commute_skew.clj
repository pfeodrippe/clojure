;; One conflict forced by a second thread. Two refs always change together: a = b.
(println "clojure" (clojure-version))
(let [a (ref 0) b (ref 0) seen (atom []) once (atom true)]
  (dosync
    (let [x @a]
      (when (compare-and-set! once true false) @(future (dosync (alter a inc) (alter b inc))))
      (swap! seen conj [x (commute b identity)])))
  (println "transaction body saw [a b] =" @seen "(a and b are always equal in every committed state)"))
(let [a (ref 0) seen (atom []) once (atom true)]
  (dosync
    (let [x @a]
      (when (compare-and-set! once true false) @(future (dosync (alter a inc))))
      (swap! seen conj [x (commute a identity) @a])))
  (println "same ref: deref, commute, deref =" @seen))
(shutdown-agents)
