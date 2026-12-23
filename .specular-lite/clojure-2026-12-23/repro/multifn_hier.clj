;; A multimethod whose :hierarchy is a dynamic var, bound to a different hierarchy in each thread. No injected pauses.
(println "clojure" (clojure-version))
(def ^:dynamic *h* (make-hierarchy))
(defmulti role (fn [k] k) :hierarchy #'*h*)
(defmethod role :admin [_] :admin) (defmethod role :guest [_] :guest)
(let [n 2000000 run (fn [want] (future (binding [*h* (derive (make-hierarchy) :ann want)] (frequencies (repeatedly n #(role :ann))))))
      one @(run :admin)]
  (println "one thread, :ann is :admin          :" one)
  (let [a (run :admin) b (run :guest)] (println "two threads, :ann is :admin in one   :" @a) (println "             and :guest in the other :" @b)))
(shutdown-agents)
