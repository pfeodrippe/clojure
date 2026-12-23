(println "clojure" (clojure-version))
(let [a (ref 0) b (ref 0) ag (agent 0)]
  (dosync (commute a (fn [x] (commute b inc) (inc x)))) (println "commute b inside commute fn of a: a b =" @a @b)
  (dosync (ref-set a 0) (ref-set b 0)) (dosync (commute a (fn [x] (alter b inc) (inc x)))) (println "alter b inside commute fn of a:   a b =" @a @b)
  (dosync (commute a (fn [x] (send ag inc) (inc x)))) (await ag) (println "send inside commute fn: actions run =" @ag)
  (println "alter of a new ref only at commit:" (let [n (volatile! 0) c (ref 0)] (try (dosync (commute a (fn [x] (when (= 2 (vswap! n inc)) (alter c inc)) (inc x)))) [@a @c] (catch Throwable t (str (class t) (ex-message t)))))))
(shutdown-agents)
