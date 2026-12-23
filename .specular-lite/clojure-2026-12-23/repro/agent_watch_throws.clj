;; No injected pauses. A watch on an agent throws: state has changed, but what the action sent is dropped.
(println "clojure" (clojure-version))
(let [log (agent []) a (agent 0 :error-mode :continue)]
  (add-watch a :w (fn [_ _ _ n] (when (= n 2) (throw (Exception. "watch failed")))))
  (dotimes [i 4] (send a (fn [x] (send log conj (inc x)) (inc x))))
  (await a) (Thread/sleep 100) (await log)
  (println "agent" @a "| messages sent by its actions" @log))
(shutdown-agents)
