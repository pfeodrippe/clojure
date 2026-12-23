;; No injected pauses. send-via on a bounded pool with the JDK's default rejection policy (AbortPolicy).
(import '[java.util.concurrent ThreadPoolExecutor TimeUnit ArrayBlockingQueue])
(println "clojure" (clojure-version))
(let [pool   (ThreadPoolExecutor. 2 2 1 TimeUnit/SECONDS (ArrayBlockingQueue. 8))
      agents (vec (repeatedly 50 #(agent 0)))
      errs   (atom 0)]
  (dotimes [_ 20] (doseq [a agents] (try (send-via pool a (fn [x] (Thread/sleep 1) (inc x))) (catch Throwable _ (swap! errs inc)))))
  (Thread/sleep 3000)                                        ; the pool has been idle for a long time now
  (println "pool active" (.getActiveCount pool) "queued" (.size (.getQueue pool)) "| exceptions seen by the senders" @errs)
  (let [stuck (filter #(pos? (.getQueueCount %)) agents)
        a (first stuck)]
    (println "agents with actions that nobody will run:" (count stuck) "of" (count agents)
             "| actions waiting for ever:" (reduce + (map #(.getQueueCount %) stuck)))
    (when a
      (println "one of them: agent-error" (agent-error a) "| state" @a)
      (send a inc) (send-off a inc)
      (println "after two more sends on Clojure's own pools, await-for 2 s returns" (await-for 2000 a) "| state" @a)
      (println "restart-agent:" (try (restart-agent a 0) (catch Exception e (ex-message e))))))
  (.shutdown pool))
(shutdown-agents)
