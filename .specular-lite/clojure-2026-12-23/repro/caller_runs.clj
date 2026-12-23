;; No injected pauses. send-via on a bounded pool with the JDK's CallerRunsPolicy.
(import '[java.util.concurrent ThreadPoolExecutor ThreadPoolExecutor$CallerRunsPolicy TimeUnit ArrayBlockingQueue])
(println "clojure" (clojure-version))
(def ^:dynamic *user* "nobody")
(def pool (ThreadPoolExecutor. 1 1 1 TimeUnit/SECONDS (ArrayBlockingQueue. 2) (ThreadPoolExecutor$CallerRunsPolicy.)))
(defn handle [user agents]
  (binding [*user* user]
    (doseq [a agents] (send-via pool a (fn [x] (Thread/sleep 1) (inc x))))
    *user*))
(let [res (frequencies (for [_ (range 200)]
             @(future (try (handle "ann" (repeatedly 6 #(agent 0))) (catch Throwable t (str (.getSimpleName (class t)) ": " (ex-message t)))))))]
  (println "200 calls of a function that binds a var and sends to agents:" res))
;; the outer binding of the calling thread is gone too
(let [seen (atom nil)
      r @(future (try (binding [*user* "outer"]
                        (try (binding [*user* "inner"] (doseq [a (repeatedly 6 #(agent 0))] (send-via pool a (fn [x] (Thread/sleep 1) x))))
                             (catch IllegalStateException _ nil))
                        (reset! seen *user*))
                      (catch IllegalStateException e (ex-message e))))]
  (println "after the inner binding ended, *user* inside the outer binding reads" (pr-str @seen) "(expected \"outer\"); leaving the outer binding:" r))
(.shutdown pool) (shutdown-agents)
